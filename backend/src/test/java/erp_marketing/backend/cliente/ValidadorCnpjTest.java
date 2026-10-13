package erp_marketing.backend.cliente;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.cliente.service.ValidadorCnpj;

class ValidadorCnpjTest {

	@Test
	void aceitaCnpjNumerico() {
		assertThat(ValidadorCnpj.valido("11222333000181")).isTrue();
	}

	/** Exemplo de CNPJ alfanumérico publicado pela Receita Federal: 12.ABC.345/01DE-35. */
	@Test
	void aceitaCnpjAlfanumerico() {
		assertThat(ValidadorCnpj.valido("12ABC34501DE35")).isTrue();
	}

	@Test
	void recusaDigitoErradoTodosIguaisLetraNoDigitoETamanhoErrado() {
		assertThat(ValidadorCnpj.valido("11222333000182")).isFalse();
		assertThat(ValidadorCnpj.valido("12ABC34501DE36")).isFalse();
		assertThat(ValidadorCnpj.valido("00000000000000")).isFalse();
		assertThat(ValidadorCnpj.valido("12ABC34501DE3A")).isFalse();
		assertThat(ValidadorCnpj.valido("1122233300018")).isFalse();
		assertThat(ValidadorCnpj.valido(null)).isFalse();
	}

}
