package erp_marketing.backend.slm.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.configuracao.service.ConfiguracaoService;
import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.cliente.ModeloLinguagem;
import erp_marketing.backend.slm.config.PropriedadesSlm;
import erp_marketing.backend.slm.dto.ContextoSlmDetalhe;
import erp_marketing.backend.slm.dto.ContextoSlmResumo;
import erp_marketing.backend.slm.dto.SituacaoSlmResponse;
import erp_marketing.backend.slm.entity.ContextoSlm;
import erp_marketing.backend.slm.entity.FinalidadeContexto;
import erp_marketing.backend.slm.repository.ContextoSlmRepository;
import jakarta.persistence.criteria.Predicate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Consultas da tela da IA interna: situação do Ollama e envios registrados em contexto_slm (rastreabilidade). */
@Service
public class ConsultaSlmService {

	private final ModeloLinguagem modelo;
	private final ConfiguracaoService configuracaoService;
	private final ContextoSlmRepository contextoRepository;
	private final PropriedadesSlm propriedades;
	private final JsonMapper jsonMapper;

	public ConsultaSlmService(ModeloLinguagem modelo, ConfiguracaoService configuracaoService,
			ContextoSlmRepository contextoRepository, PropriedadesSlm propriedades, JsonMapper jsonMapper) {
		this.modelo = modelo;
		this.configuracaoService = configuracaoService;
		this.contextoRepository = contextoRepository;
		this.propriedades = propriedades;
		this.jsonMapper = jsonMapper;
	}

	/** O Ollama responde? O modelo configurado está instalado? */
	public SituacaoSlmResponse situacao() {
		String configurado = configuracaoService.obter().getModeloSlm();
		List<String> instalados;
		boolean acessivel;
		String mensagem = "";
		try {
			instalados = modelo.modelosInstalados();
			acessivel = true;
		} catch (FalhaSlmException e) {
			instalados = List.of();
			acessivel = false;
			mensagem = e.getMessage();
		}
		boolean instalado = instalados.contains(configurado);
		if (acessivel && !instalado) {
			mensagem = "O modelo configurado (\"" + configurado + "\") não está instalado. Instale com: "
					+ "docker compose exec slm ollama pull " + configurado;
		}
		return new SituacaoSlmResponse(propriedades.url(), acessivel, configurado, instalado, instalados,
				propriedades.numCtx(), propriedades.temperatura(), propriedades.timeoutSegundos(), mensagem);
	}

	@Transactional(readOnly = true)
	public Page<ContextoSlmResumo> listar(FinalidadeContexto finalidade, LocalDate dataInicio, LocalDate dataFim,
			Pageable pageable) {
		Specification<ContextoSlm> filtro = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (finalidade != null) {
				condicoes.add(cb.equal(root.get("finalidade"), finalidade));
			}
			if (dataInicio != null) {
				condicoes.add(cb.greaterThanOrEqualTo(root.get("geradoEm"), dataInicio.atStartOfDay()));
			}
			if (dataFim != null) {
				condicoes.add(cb.lessThan(root.get("geradoEm"), dataFim.plusDays(1).atStartOfDay()));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		return contextoRepository.findAll(filtro, pageable).map(ContextoSlmResumo::de);
	}

	/** Um envio completo, com a mensagem separada em pedido (texto) e dados (JSON) para facilitar a leitura. */
	@Transactional(readOnly = true)
	public ContextoSlmDetalhe detalhar(Long id) {
		ContextoSlm c = contextoRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Envio à IA interna não encontrado."));
		JsonNode conteudo = jsonMapper.readTree(c.getConteudo());
		JsonNode mensagens = conteudo.path("messages");
		String instrucoes = mensagens.path(0).path("content").asString("");
		String mensagem = mensagens.path(1).path("content").asString("");

		String pedido = mensagem;
		JsonNode dados = null;
		int marcador = mensagem.indexOf(PromptsSlm.MARCADOR_DADOS);
		if (marcador >= 0) {
			// O JSON compacto ocupa uma linha só, logo depois do marcador. O texto da tarefa pode vir depois dele
			// (formato atual) ou antes (envios antigos); a correção da nova tentativa vem sempre no fim.
			String antes = mensagem.substring(0, marcador).strip();
			String resto = mensagem.substring(marcador + PromptsSlm.MARCADOR_DADOS.length()).stripLeading();
			int fimLinha = resto.indexOf('\n');
			String json = fimLinha >= 0 ? resto.substring(0, fimLinha) : resto;
			String depois = fimLinha >= 0 ? resto.substring(fimLinha).strip() : "";
			try {
				dados = jsonMapper.readTree(json);
				pedido = (antes + "\n\n" + depois).strip();
			} catch (JacksonException e) {
				dados = null;
			}
		}
		return new ContextoSlmDetalhe(ContextoSlmResumo.de(c), conteudo, instrucoes, pedido, dados, c.getResposta());
	}

}
