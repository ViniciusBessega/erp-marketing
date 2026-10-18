package erp_marketing.backend.campanha.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import erp_marketing.backend.campanha.dto.CampanhaRequest;
import erp_marketing.backend.campanha.dto.RegenerarBriefingRequest;
import erp_marketing.backend.campanha.dto.SugestoesRequest;
import erp_marketing.backend.campanha.dto.TarefaIa;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.iaexterna.FalhaIaExternaException;
import erp_marketing.backend.iaexterna.FilaIaExterna;
import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.service.FilaSlm;

/**
 * Pedidos à IA em segundo plano. Em CPU, um briefing leva minutos, e a IA externa pode levar mais de um minuto
 * com as novas tentativas: o usuário não precisa ficar parado na tela esperando.
 * <ol>
 * <li>A parte rápida (validar loja, canal, produto com saldo e montar os dados) roda na hora: um erro de
 * preenchimento aparece logo, como em qualquer formulário.</li>
 * <li>A parte demorada entra numa fila que atende um pedido por vez: a {@link FilaSlm} para a SLM e a
 * {@link FilaIaExterna} para a IA externa.</li>
 * <li>A tela consulta a tarefa de tempos em tempos e avisa quando ela termina.</li>
 * </ol>
 * As tarefas ficam só na memória (as últimas {@value #GUARDADAS}): se o sistema for reiniciado, as que estavam na
 * fila se perdem e é só pedir de novo. O que foi enviado e respondido continua em contexto_slm, e a campanha
 * criada continua no banco.
 */
@Service
public class TarefasIaService {

	private static final Logger log = LoggerFactory.getLogger(TarefasIaService.class);
	static final int GUARDADAS = 50;

	private final CampanhaService campanhaService;
	private final GeracaoConteudoService geracaoService;
	private final FilaSlm fila;
	private final FilaIaExterna filaIaExterna;

	/** ConcurrentHashMap: é lido pelas requisições da tela e escrito pela thread da fila ao mesmo tempo. */
	private final Map<Long, TarefaIa> tarefas = new ConcurrentHashMap<>();
	private final AtomicLong sequencia = new AtomicLong();

	public TarefasIaService(CampanhaService campanhaService, GeracaoConteudoService geracaoService, FilaSlm fila,
			FilaIaExterna filaIaExterna) {
		this.campanhaService = campanhaService;
		this.geracaoService = geracaoService;
		this.fila = fila;
		this.filaIaExterna = filaIaExterna;
	}

	/** RF48 em segundo plano. */
	public TarefaIa pedirSugestoes(SugestoesRequest pedido, Long usuarioId) {
		CampanhaService.PreparoSugestoes preparo = campanhaService.prepararSugestoes(pedido, usuarioId);
		TarefaIa tarefa = registrar(TarefaIa.Tipo.SUGESTOES, "Sugestões para a loja " + preparo.lojaNome(),
				usuarioId, null, preparo.pedido());
		executar(fila::executar, tarefa.id(), () -> {
			var sugestoes = campanhaService.sugerir(preparo);
			atualizar(tarefa.id(), t -> t.concluida(null, sugestoes));
		});
		return tarefa;
	}

	/** RF49, RF50 em segundo plano: quando termina, a tarefa traz o id da campanha criada. */
	public TarefaIa criarCampanha(CampanhaRequest pedido, Long usuarioId) {
		CampanhaService.PreparoCriacao criacao = campanhaService.prepararCriacao(pedido, usuarioId, null);
		String produto = criacao.preparo().candidatos().stream()
				.filter(c -> c.id().equals(pedido.produtoId()))
				.map(c -> " (" + c.nome() + ")")
				.findFirst().orElse("");
		TarefaIa tarefa = registrar(TarefaIa.Tipo.BRIEFING,
				"Briefing para a loja " + criacao.preparo().loja().getNome() + produto, usuarioId, null, null);
		executar(fila::executar, tarefa.id(), () -> {
			Long campanhaId = campanhaService.concluirCriacao(criacao);
			atualizar(tarefa.id(), t -> t.concluida(campanhaId, null));
		});
		return tarefa;
	}

	/** Novo briefing de um rascunho em segundo plano. */
	public TarefaIa regenerarBriefing(Long campanhaId, RegenerarBriefingRequest pedido, Long usuarioId) {
		CampanhaService.PreparoNovoBriefing novo = campanhaService.prepararNovoBriefing(campanhaId, pedido, usuarioId);
		boolean comInstrucoes = pedido != null && pedido.instrucoes() != null && !pedido.instrucoes().isBlank();
		TarefaIa tarefa = registrar(TarefaIa.Tipo.NOVO_BRIEFING, "Novo briefing da campanha nº " + campanhaId
				+ (comInstrucoes ? " (com as suas instruções)" : ""),
				usuarioId, campanhaId, null);
		executar(fila::executar, tarefa.id(), () -> {
			campanhaService.concluirNovoBriefing(novo);
			atualizar(tarefa.id(), t -> t.concluida(null, null));
		});
		return tarefa;
	}

	/**
	 * RF52–RF54 em segundo plano: imagem e legenda na IA externa. Usa a fila da IA externa, que não espera a SLM.
	 * Recusa um segundo pedido para a mesma campanha enquanto o primeiro não termina.
	 */
	public TarefaIa gerarConteudo(Long campanhaId, Long usuarioId) {
		boolean emAndamento = tarefas.values().stream().anyMatch(t -> t.tipo() == TarefaIa.Tipo.GERACAO
				&& campanhaId.equals(t.campanhaId()) && t.situacao().ativa());
		if (emAndamento) {
			throw new NegocioException("Já há uma geração de imagem e legenda em andamento para esta campanha.");
		}
		GeracaoConteudoService.PreparoGeracao preparo = geracaoService.preparar(campanhaId);
		TarefaIa tarefa = registrar(TarefaIa.Tipo.GERACAO, "Imagem e legenda da campanha nº " + campanhaId + " ("
				+ preparo.produtoNome() + ")", usuarioId, campanhaId, null);
		executar(filaIaExterna::executar, tarefa.id(), () -> {
			geracaoService.gerar(preparo);
			atualizar(tarefa.id(), t -> t.concluida(null, null));
		});
		return tarefa;
	}

	/** Da mais nova para a mais antiga. */
	public List<TarefaIa> listar() {
		return tarefas.values().stream().sorted(Comparator.comparing(TarefaIa::id).reversed()).toList();
	}

	public TarefaIa obter(Long id) {
		TarefaIa tarefa = tarefas.get(id);
		if (tarefa == null) {
			throw new RecursoNaoEncontradoException("Pedido à IA não encontrado. Os pedidos ficam guardados só "
					+ "enquanto o sistema está ligado; se ele foi reiniciado, faça o pedido de novo.");
		}
		return tarefa;
	}

	// ------------------------------------------------------------------ auxiliares

	private TarefaIa registrar(TarefaIa.Tipo tipo, String descricao, Long usuarioId, Long campanhaId,
			SugestoesRequest pedidoSugestoes) {
		TarefaIa tarefa = TarefaIa.nova(sequencia.incrementAndGet(), tipo, descricao, usuarioId, campanhaId,
				pedidoSugestoes);
		tarefas.put(tarefa.id(), tarefa);
		esquecerAntigas();
		return tarefa;
	}

	/** Coloca o trabalho na fila informada; quando chega a vez, marca EM_ANDAMENTO e, se der erro, guarda a mensagem. */
	private void executar(Consumer<Runnable> fila, Long id, Runnable trabalho) {
		fila.accept(() -> {
			atualizar(id, TarefaIa::emAndamento);
			try {
				trabalho.run();
			} catch (FalhaSlmException | FalhaIaExternaException | NegocioException | RecursoNaoEncontradoException e) {
				atualizar(id, t -> t.comErro(e.getMessage()));
			} catch (RuntimeException e) {
				log.error("Erro inesperado no pedido {} à IA interna", id, e);
				atualizar(id, t -> t.comErro("Erro inesperado: " + e.getMessage()));
			}
		});
	}

	private void atualizar(Long id, UnaryOperator<TarefaIa> mudanca) {
		tarefas.computeIfPresent(id, (chave, tarefa) -> mudanca.apply(tarefa));
	}

	/** Guarda só as últimas tarefas; as que ainda estão na fila ou rodando nunca são esquecidas. */
	private void esquecerAntigas() {
		List<TarefaIa> terminadas = listar().stream().filter(t -> !t.situacao().ativa()).toList();
		terminadas.stream().skip(GUARDADAS).forEach(t -> tarefas.remove(t.id()));
	}

}
