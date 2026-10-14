package erp_marketing.backend.comum.texto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** RN21: termos proibidos sem diferenciar maiúsculas e acentos, como palavra inteira. */
class VerificadorTermosTest {

	@Test
	void ignoraMaiusculasEAcentos() {
		assertThat(VerificadorTermos.encontrar("Grande PROMOÇÃO de verão", List.of("promocao")))
				.containsExactly("promocao");
		assertThat(VerificadorTermos.encontrar("grande promocao", List.of("Promoção"))).containsExactly("Promoção");
	}

	@Test
	void exigePalavraInteira() {
		assertThat(VerificadorTermos.encontrar("Preço baratíssimo", List.of("barato"))).isEmpty();
		assertThat(VerificadorTermos.encontrar("Muito barato!", List.of("barato"))).containsExactly("barato");
	}

	@Test
	void encontraExpressaoComVariasPalavras() {
		assertThat(VerificadorTermos.encontrar("Só hoje: QUEIMA de estoque", List.of("queima de estoque", "grátis")))
				.containsExactly("queima de estoque");
	}

	@Test
	void textoNuloOuTermoVazioNaoEncontraNada() {
		assertThat(VerificadorTermos.encontrar(null, List.of("barato"))).isEmpty();
		assertThat(VerificadorTermos.encontrar("barato", List.of(" "))).isEmpty();
	}

	@Test
	void normalizaParaMinusculasSemAcento() {
		assertThat(VerificadorTermos.normalizar("Ação Única")).isEqualTo("acao unica");
	}

}
