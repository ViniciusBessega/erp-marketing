package erp_marketing.backend.slm.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

/**
 * Fila dos pedidos à SLM que rodam em segundo plano (sugestões, briefings, carga inicial e comparação de
 * modelos), executados UM de cada vez: em CPU, dois pedidos ao mesmo tempo dividem o processador, ficam os dois
 * mais lentos e distorcem os tempos medidos. Quem pede recebe a resposta na hora e a tela acompanha a situação.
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
