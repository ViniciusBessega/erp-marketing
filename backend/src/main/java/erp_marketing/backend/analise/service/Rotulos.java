package erp_marketing.backend.analise.service;

import java.time.YearMonth;

/** Textos em português das chaves das análises, usados na tela e, mais adiante, no contexto da SLM. */
final class Rotulos {

	private static final String[] MESES = { "jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out",
			"nov", "dez" };

	/** Índice = dia da semana ISO (1 = segunda ... 7 = domingo). */
	private static final String[] DIAS_SEMANA = { "", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado",
			"Domingo" };

	private Rotulos() {
	}

	/** 2026-10 → "out/2026" */
	static String mes(YearMonth mes) {
		return MESES[mes.getMonthValue() - 1] + "/" + mes.getYear();
	}

	static String diaSemana(int isoDow) {
		return DIAS_SEMANA[isoDow];
	}

	/** 9 → "09h" */
	static String hora(int hora) {
		return "%02dh".formatted(hora);
	}

	static String formaPagamento(String forma) {
		return switch (forma) {
			case "DINHEIRO" -> "Dinheiro";
			case "PIX" -> "Pix";
			case "DEBITO" -> "Débito";
			case "CREDITO" -> "Crédito";
			case "BOLETO" -> "Boleto";
			default -> "Outro";
		};
	}

	static String genero(String genero) {
		return switch (genero) {
			case "FEMININO" -> "Feminino";
			case "MASCULINO" -> "Masculino";
			case "OUTRO" -> "Outro";
			default -> "Não informado";
		};
	}

	/** Cidade vazia (cliente sem cidade cadastrada) → "Não informada". */
	static String cidade(String cidade) {
		return cidade == null || cidade.isEmpty() ? "Não informada" : cidade;
	}

}
