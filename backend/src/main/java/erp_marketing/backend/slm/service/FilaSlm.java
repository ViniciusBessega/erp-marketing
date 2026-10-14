package erp_marketing.backend.slm.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

/**
 * Fila das tarefas demoradas da SLM (carga inicial e comparação de modelos), executadas em segundo plano,
 * UMA de cada vez: em CPU, dois modelos gerando ao mesmo tempo dividem o processador e distorcem os tempos
 * medidos. A tela acompanha o progresso consultando o servidor de tempos em tempos.
 */
@Component
public class FilaSlm {

	private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "fila-slm");
		t.setDaemon(true);
		return t;
	});

	public void executar(Runnable tarefa) {
		executor.execute(tarefa);
	}

	@PreDestroy
	void encerrar() {
		executor.shutdownNow();
	}

}
