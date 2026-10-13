package erp_marketing.backend.cliente.service;

/**
 * Conferência dos dígitos verificadores do CPF. O CHECK ck_cliente_cpf do banco só garante 11 dígitos;
 * esta classe recusa CPFs que não existem (ex.: 123.456.789-00 ou 111.111.111-11).
 */
public final class ValidadorCpf {

	private ValidadorCpf() {
	}

	/** @param cpf só dígitos */
	public static boolean valido(String cpf) {
		if (cpf == null || !cpf.matches("\\d{11}")) {
			return false;
		}
		// Todos os dígitos iguais passam no cálculo, mas não são CPFs válidos
		if (cpf.chars().distinct().count() == 1) {
			return false;
		}
		return digito(cpf, 9) == cpf.charAt(9) - '0' && digito(cpf, 10) == cpf.charAt(10) - '0';
	}

	/** Calcula o dígito verificador na posição informada (9 = primeiro, 10 = segundo) a partir dos anteriores. */
	private static int digito(String cpf, int posicao) {
		int soma = 0;
		for (int i = 0; i < posicao; i++) {
			soma += (cpf.charAt(i) - '0') * (posicao + 1 - i);
		}
		int resto = (soma * 10) % 11;
		return resto == 10 ? 0 : resto;
	}

}
