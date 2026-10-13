package erp_marketing.backend.cliente;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.cliente.service.ValidadorCpf;

class ValidadorCpfTest {

	@Test
	void aceitaCpfsComDigitosVerificadoresCorretos() {
		assertThat(ValidadorCpf.valido("52998224725")).isTrue();
		assertThat(ValidadorCpf.valido("11144477735")).isTrue();
	}

	@Test
	void recusaDigitoErradoTodosIguaisETamanhoErrado() {
		assertThat(ValidadorCpf.valido("52998224726")).isFalse();
		assertThat(ValidadorCpf.valido("11111111111")).isFalse();
		assertThat(ValidadorCpf.valido("5299822472")).isFalse();
		assertThat(ValidadorCpf.valido(null)).isFalse();
	}

}
