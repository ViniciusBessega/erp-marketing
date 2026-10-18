package erp_marketing.backend.iaexterna;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

/**
 * Fila das gerações de imagem e legenda que rodam em segundo plano, uma de cada vez. É separada da fila da SLM:
 * a IA externa roda fora do servidor e não disputa o processador com o Ollama, então não precisa esperar um
 * briefing terminar.
 */
@Component
public class FilaIaExterna {

	private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "fila-ia-externa");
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
