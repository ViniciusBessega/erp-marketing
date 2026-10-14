package erp_marketing.backend.comum.texto;

import java.text.Normalizer;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * RN21: procura termos proibidos num texto sem diferenciar maiúsculas e acentos ("PROMOÇÃO" acha "promocao").
 * O termo precisa aparecer como palavra (ou expressão) inteira: "barato" não acha "baratissimo".
 * Usado pela SLM (etapa 7) e na aprovação da legenda (etapa 8).
 */
public final class VerificadorTermos {

	/** Marcas de acento que sobram depois de decompor as letras (ç → c + ¸). */
	private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");

	private VerificadorTermos() {
	}

	/** Minúsculas e sem acentos: "Promoção" → "promocao". */
	public static String normalizar(String texto) {
		if (texto == null) {
			return "";
		}
		String decomposto = Normalizer.normalize(texto, Normalizer.Form.NFD);
		return ACENTOS.matcher(decomposto).replaceAll("").toLowerCase(Locale.ROOT);
	}

	/** Os termos (como foram cadastrados) que aparecem no texto, na ordem da lista. */
	public static List<String> encontrar(String texto, Collection<String> termos) {
		String normalizado = normalizar(texto);
		return termos.stream()
				.filter(termo -> !normalizar(termo).isBlank())
				.filter(termo -> palavraInteira(normalizar(termo).trim()).matcher(normalizado).find())
				.toList();
	}

	/** O termo sem letra ou número colado antes ou depois (\b não funciona bem com caracteres acentuados). */
	private static Pattern palavraInteira(String termo) {
		return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(termo) + "(?![\\p{L}\\p{N}])");
	}

}
