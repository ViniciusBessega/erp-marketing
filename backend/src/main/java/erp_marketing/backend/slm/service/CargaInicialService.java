package erp_marketing.backend.slm.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.cliente.ModeloLinguagem;
import erp_marketing.backend.slm.config.PropriedadesSlm;
import erp_marketing.backend.slm.dto.CargaInicialResponse;
import erp_marketing.backend.slm.dto.ContextoSlmResumo;
import erp_marketing.backend.slm.dto.DiagnosticoInicial;
import erp_marketing.backend.slm.dto.ProgressoCarga;
import erp_marketing.backend.slm.entity.ContextoSlm;
import erp_marketing.backend.slm.entity.FinalidadeContexto;
import erp_marketing.backend.slm.repository.ContextoSlmRepository;
import erp_marketing.backend.slm.service.DadosSlm.ParaCargaInicial;

/**
 * RF46 — carga inicial de conhecimento. Na primeira vez que o sistema liga numa empresa que já tem vendas, calcula
 * as análises do histórico de cada loja, envia à SLM e pede um diagnóstico do negócio. Pode demorar (é também a
 * primeira vez que o modelo é carregado na memória), por isso roda em segundo plano e informa o progresso (RNF07).
 * <p>
 * O modelo base não "guarda" nada entre chamadas: o que faz a SLM conhecer a empresa é receber os dados
 * agregados atualizados em cada envio (RF47). A carga inicial registra o primeiro retrato completo
 * (contexto_slm do tipo CARGA_INICIAL) e devolve ao Administrador o que a SLM entendeu do negócio.
 * <p>
 * Depois que uma carga dá certo, ela não roda mais sozinha. Como sugestões e briefings já levam os dados do dia,
 * refazer a carga só atualiza o diagnóstico; a tela avisa quando ele passa de app.slm.dias-atualizar-carga dias.
 */
@Service
public class CargaInicialService {

	private static final Logger log = LoggerFactory.getLogger(CargaInicialService.class);

	private final MontadorContexto montador;
	private final SlmService slmService;
	private final ModeloLinguagem modelo;
	private final ConfiguracaoService configuracaoService;
	private final ContextoSlmRepository contextoRepository;
	private final FilaSlm fila;
	private final PropriedadesSlm propriedades;
	private final JdbcTemplate jdbc;

	/** Progresso da execução atual. volatile: escrito pela thread da fila e lido pelas requisições da tela. */
	private volatile ProgressoCarga progresso = ProgressoCarga.naoIniciada();

	public CargaInicialService(MontadorContexto montador, SlmService slmService, ModeloLinguagem modelo,
			ConfiguracaoService configuracaoService, ContextoSlmRepository contextoRepository, FilaSlm fila,
			PropriedadesSlm propriedades, JdbcTemplate jdbc) {
		this.montador = montador;
		this.slmService = slmService;
		this.modelo = modelo;
		this.configuracaoService = configuracaoService;
		this.contextoRepository = contextoRepository;
		this.fila = fila;
		this.propriedades = propriedades;
		this.jdbc = jdbc;
	}

	/**
	 * Ao ligar o sistema: se a carga inicial nunca foi tentada e já existem vendas, ela começa sozinha.
	 * Se já foi tentada e falhou, NÃO tenta de novo a cada reinício (ocuparia o processador por minutos a cada
	 * vez): o Administrador repete pela tela (Inteligência artificial → Situação e carga inicial).
	 */
	@EventListener(ApplicationReadyEvent.class)
	public void aoLigar() {
		if (!propriedades.cargaInicialAutomatica()
				|| contextoRepository.existsByFinalidade(FinalidadeContexto.CARGA_INICIAL)) {
			return;
		}
		Boolean temVendas = jdbc.queryForObject(
				"select exists (select 1 from venda where status = 'CONCLUIDA')", Boolean.class);
		if (Boolean.TRUE.equals(temVendas)) {
			log.info("Primeira ligação com vendas existentes: iniciando a carga inicial da SLM (RF46).");
			iniciar(null);
		}
	}

	/** Coloca a carga inicial na fila. usuarioId nulo = iniciada automaticamente. */
	public synchronized ProgressoCarga iniciar(Long usuarioId) {
		if (progresso.emAndamento()) {
			throw new NegocioException("A carga inicial já está em andamento.");
		}
		progresso = new ProgressoCarga(ProgressoCarga.EM_ANDAMENTO, 0, "Aguardando a vez na fila da IA interna",
				null, LocalDateTime.now(), null);
		fila.executar(() -> executar(usuarioId));
		return progresso;
	}

	@Transactional(readOnly = true)
	public CargaInicialResponse consultar() {
		ContextoSlm ultima = contextoRepository
				.findFirstByFinalidadeAndRespostaIsNotNullAndErroIsNullOrderByIdDesc(FinalidadeContexto.CARGA_INICIAL)
				.orElse(null);
		int dias = propriedades.diasAtualizarCarga();
		boolean atualizar = ultima != null && ultima.getGeradoEm().isBefore(LocalDateTime.now().minusDays(dias));
		return new CargaInicialResponse(progresso, ultima == null ? null : ContextoSlmResumo.de(ultima),
				ultima == null ? null : slmService.ler(ultima.getResposta(), DiagnosticoInicial.class), dias,
				atualizar);
	}

	/** Roda na thread da fila. Cada passo atualiza o progresso que a tela consulta. */
	private void executar(Long usuarioId) {
		try {
			etapa(5, "Conferindo se a IA interna (Ollama) está no ar e com o modelo instalado");
			String nomeModelo = configuracaoService.obter().getModeloSlm();
			if (!modelo.modelosInstalados().contains(nomeModelo)) {
				throw new NegocioException("O modelo \"" + nomeModelo + "\" não está instalado no Ollama. "
						+ "Instale com: docker compose exec slm ollama pull " + nomeModelo);
			}

			int lojas = Math.max(montador.quantidadeLojasAtivas(), 1);
			etapa(10, "Calculando as análises de vendas das lojas");
			ParaCargaInicial dados = montador.paraCargaInicial(feitas -> etapa(10 + 40 * feitas / lojas,
					"Calculando as análises de vendas: loja " + feitas + " de " + lojas));

			etapa(55, "Enviando os dados à IA interna e aguardando o diagnóstico. Na primeira vez o modelo é "
					+ "carregado na memória, o que pode levar alguns minutos");
			LocalDate hoje = LocalDate.now();
			SlmService.Envio envio = new SlmService.Envio(FinalidadeContexto.CARGA_INICIAL,
					PromptsSlm.cargaInicial(slmService.json(dados)), EsquemasJson.diagnostico(),
					MontadorContexto.inicioCargaInicial(hoje), hoje, usuarioId, true);
			slmService.enviar(envio, DiagnosticoInicial.class, ValidadorRespostaSlm::validar);

			progresso = new ProgressoCarga(ProgressoCarga.CONCLUIDA, 100, "Carga inicial concluída", null,
					progresso.inicio(), LocalDateTime.now());
			log.info("Carga inicial da SLM concluída.");
		} catch (FalhaSlmException | NegocioException e) {
			falhou(e.getMessage());
		} catch (RuntimeException e) {
			log.error("Erro inesperado na carga inicial da SLM", e);
			falhou("Erro inesperado: " + e.getMessage());
		}
	}

	private void etapa(int percentual, String descricao) {
		progresso = new ProgressoCarga(ProgressoCarga.EM_ANDAMENTO, percentual, descricao, null, progresso.inicio(),
				null);
	}

	private void falhou(String mensagem) {
		log.warn("Carga inicial da SLM falhou: {}", mensagem);
		progresso = new ProgressoCarga(ProgressoCarga.ERRO, progresso.percentual(), progresso.etapa(), mensagem,
				progresso.inicio(), LocalDateTime.now());
	}

}
