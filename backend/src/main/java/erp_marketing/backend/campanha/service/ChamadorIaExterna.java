package erp_marketing.backend.campanha.service;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.resilience.retry.MethodRetryPredicate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import erp_marketing.backend.campanha.entity.ChamadaApiExterna;
import erp_marketing.backend.campanha.repository.CampanhaRepository;
import erp_marketing.backend.campanha.repository.ChamadaApiExternaRepository;
import erp_marketing.backend.iaexterna.ConteudoGerado;
import erp_marketing.backend.iaexterna.FalhaIaExternaException;
import erp_marketing.backend.iaexterna.GeradorConteudoExterno;
import erp_marketing.backend.iaexterna.PedidoConteudo;

/**
 * Chama a IA externa com novas tentativas (RNF10) usando o @Retryable nativo do Spring Framework 7.
 * <p>
 * Fica num bean separado do GeracaoConteudoService porque o @Retryable funciona por proxy: o Spring envolve este
 * objeto e repete o método quando ele lança uma falha passageira. Se o método fosse chamado de dentro da mesma
 * classe, a chamada não passaria pelo proxy e não haveria nova tentativa.
 * <p>
 * Cada tentativa que falha grava sua linha em chamada_api_externa (RF58) antes de lançar a falha. A tentativa que
 * dá certo NÃO grava aqui: devolve a duração e o GeracaoConteudoService grava a chamada junto com a geração, na
 * mesma transação, para nunca existir uma geração sem a sua chamada.
 */
@Component
public class ChamadorIaExterna {

	private static final Logger log = LoggerFactory.getLogger(ChamadorIaExterna.class);
	private static final long NANOS_POR_MS = 1_000_000L;

	private final GeradorConteudoExterno gerador;
	private final ChamadaApiExternaRepository chamadaRepository;
	private final CampanhaRepository campanhaRepository;
	private final TransactionTemplate transacao;

	public ChamadorIaExterna(GeradorConteudoExterno gerador, ChamadaApiExternaRepository chamadaRepository,
			CampanhaRepository campanhaRepository, TransactionTemplate transacao) {
		this.gerador = gerador;
		this.chamadaRepository = chamadaRepository;
		this.campanhaRepository = campanhaRepository;
		this.transacao = transacao;
	}

	/** A resposta da tentativa que deu certo, com a duração dela, para gravar a chamada. */
	public record Resultado(ConteudoGerado conteudo, int duracaoMs, String provedor) {
	}

	/** Só as falhas passageiras (tempo esgotado, servidor fora do ar, resposta sem imagem) ganham nova tentativa. */
	public static class RepetirSeTransitoria implements MethodRetryPredicate {
		@Override
		public boolean shouldRetry(Method method, Throwable falha) {
			return falha instanceof FalhaIaExternaException f && f.isTransitoria();
		}
	}

	/**
	 * Uma tentativa; o proxy do Spring repete até app.ia-externa.novas-tentativas vezes, esperando
	 * app.ia-externa.espera-nova-tentativa-ms e dobrando a espera a cada vez. Esgotadas as tentativas, a última
	 * falha chega a quem chamou.
	 */
	@Retryable(predicate = RepetirSeTransitoria.class, maxRetriesString = "${app.ia-externa.novas-tentativas}",
			delayString = "${app.ia-externa.espera-nova-tentativa-ms}", multiplier = 2)
	public Resultado chamar(Long campanhaId, PedidoConteudo pedido) {
		long inicio = System.nanoTime();
		try {
			ConteudoGerado conteudo = gerador.gerar(pedido);
			return new Resultado(conteudo, duracao(inicio), gerador.provedor());
		} catch (FalhaIaExternaException e) {
			registrarFalha(campanhaId, duracao(inicio), e.getMessage());
			log.info("Chamada à IA externa da campanha {} falhou ({}): {}", campanhaId,
					e.isTransitoria() ? "passageira" : "definitiva", e.getMessage());
			throw e;
		} catch (RuntimeException e) {
			registrarFalha(campanhaId, duracao(inicio), "Erro inesperado: " + e.getMessage());
			throw e;
		}
	}

	private void registrarFalha(Long campanhaId, int duracaoMs, String mensagem) {
		transacao.executeWithoutResult(status -> {
			ChamadaApiExterna c = new ChamadaApiExterna();
			c.setCampanha(campanhaRepository.getReferenceById(campanhaId));
			c.setProvedor(gerador.provedor());
			c.setDataHora(LocalDateTime.now());
			c.setDuracaoMs(duracaoMs);
			c.setSucesso(false);
			c.setMensagemErro(mensagem == null ? "Erro sem mensagem." : mensagem);
			chamadaRepository.save(c);
		});
	}

	private static int duracao(long inicioNanos) {
		return (int) ((System.nanoTime() - inicioNanos) / NANOS_POR_MS);
	}

}
