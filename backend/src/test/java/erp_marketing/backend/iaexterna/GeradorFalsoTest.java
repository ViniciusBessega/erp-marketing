package erp_marketing.backend.iaexterna;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** O gerador falso escreve no placeholder o mesmo letreiro que o prompt pede à IA externa. */
class GeradorFalsoTest {

	@Test
	void encontraOLetreiroPedidoNoPrompt() {
		String prompt = "Regras:\n- Escreva na imagem, em destaque, exatamente este letreiro em português: "
				+ "\"Seu setup no próximo nível\". Copie as letras...";

		assertThat(GeradorFalso.letreiro(prompt)).isEqualTo("Seu setup no próximo nível");
		assertThat(GeradorFalso.letreiro("- Não escreva nenhum texto na imagem")).isNull();
	}

}
