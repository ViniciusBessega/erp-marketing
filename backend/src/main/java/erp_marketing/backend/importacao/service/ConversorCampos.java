package erp_marketing.backend.importacao.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Converte o texto de uma célula do CSV no tipo Java. Aceita os formatos que uma planilha brasileira costuma gerar:
 * decimais com vírgula ("1.234,50") ou ponto ("1234.50"), datas dd/MM/aaaa e opções sem acento ou em minúsculas.
 * Quando o texto não serve, lança {@link CampoInvalidoException} com a explicação em português.
 */
public final class ConversorCampos {

	// "uuuu" e STRICT: rejeita datas como 31/02/2026 em vez de ajustar para 28/02
	private static final List<DateTimeFormatter> FORMATOS_DATA = List.of(
			DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT));

	private static final List<DateTimeFormatter> FORMATOS_DATA_HORA = List.of(
			DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss").withResolverStyle(ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT),
			DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm[:ss]").withResolverStyle(ResolverStyle.STRICT));

	private ConversorCampos() {
	}

	/** Valor informado não pode ser convertido; a mensagem vai para o relatório de erros. */
	public static class CampoInvalidoException extends RuntimeException {
		public CampoInvalidoException(String mensagem) {
			super(mensagem);
		}
	}

	/**
	 * Decimal com no máximo 2 casas. Com vírgula, o ponto é separador de milhar ("1.234,50");
	 * sem vírgula, o ponto é o separador decimal ("1234.50"). Aceita "R$" na frente.
	 */
	public static BigDecimal decimal(String texto) {
		String limpo = texto.replace("R$", "").replace(" ", "");
		if (limpo.contains(",")) {
			limpo = limpo.replace(".", "").replace(',', '.');
		}
		try {
			BigDecimal valor = new BigDecimal(limpo);
			if (valor.scale() > 2) {
				throw new CampoInvalidoException("Use no máximo 2 casas decimais: \"" + texto + "\".");
			}
			return valor;
		} catch (NumberFormatException e) {
			throw new CampoInvalidoException("\"" + texto + "\" não é um número válido. Exemplo: 149,90.");
		}
	}

	public static int inteiro(String texto) {
		try {
			return Integer.parseInt(texto.replace(" ", ""));
		} catch (NumberFormatException e) {
			throw new CampoInvalidoException("\"" + texto + "\" não é um número inteiro.");
		}
	}

	/** Data no formato dd/MM/aaaa (também aceita aaaa-MM-dd). */
	public static LocalDate data(String texto) {
		for (DateTimeFormatter formato : FORMATOS_DATA) {
			try {
				return LocalDate.parse(texto, formato);
			} catch (DateTimeParseException e) {
				// tenta o próximo formato
			}
		}
		throw new CampoInvalidoException("Data inválida: \"" + texto + "\". Use dd/mm/aaaa, ex.: 25/12/2026.");
	}

	/** Data e hora no formato dd/MM/aaaa HH:mm (também aceita segundos e o formato ISO). */
	public static LocalDateTime dataHora(String texto) {
		for (DateTimeFormatter formato : FORMATOS_DATA_HORA) {
			try {
				return LocalDateTime.parse(texto, formato);
			} catch (DateTimeParseException e) {
				// tenta o próximo formato
			}
		}
		throw new CampoInvalidoException(
				"Data e hora inválidas: \"" + texto + "\". Use dd/mm/aaaa hh:mm, ex.: 25/12/2026 14:30.");
	}

	/**
	 * Valor de enum escrito de forma amigável: "balcão", "Pix", "prefiro não informar".
	 * Compara sem acentos e sem diferenciar maiúsculas; espaços e hífens viram "_".
	 *
	 * @param apelidos outras formas aceitas (chaves já normalizadas, ex.: "PREFIRO_NAO_INFORMAR")
	 */
	public static <E extends Enum<E>> E opcao(String texto, Class<E> tipo, Map<String, E> apelidos) {
		String chave = semAcentos(texto).trim().toUpperCase().replaceAll("[\\s-]+", "_");
		for (E constante : tipo.getEnumConstants()) {
			if (constante.name().equals(chave)) {
				return constante;
			}
		}
		if (apelidos.containsKey(chave)) {
			return apelidos.get(chave);
		}
		String validas = Arrays.stream(tipo.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));
		throw new CampoInvalidoException("\"" + texto + "\" não é uma opção válida. Use: " + validas + ".");
	}

	/**
	 * Forma usada para comparar nomes: minúsculas, sem acentos e com espaços simples.
	 * "  Calçados  Femininos" e "calcados femininos" ficam iguais.
	 */
	public static String normalizar(String texto) {
		return semAcentos(texto).trim().replaceAll("\\s+", " ").toLowerCase();
	}

	/** Só letras e números, em maiúsculas: "529.982.247-25" → "52998224725". Usado em CPF e CNPJ. */
	public static String documento(String texto) {
		return texto.replaceAll("[^0-9A-Za-z]", "").toUpperCase();
	}

	private static String semAcentos(String texto) {
		return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
	}

}
