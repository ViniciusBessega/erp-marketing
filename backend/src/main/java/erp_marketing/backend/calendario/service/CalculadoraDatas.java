package erp_marketing.backend.calendario.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;

import erp_marketing.backend.calendario.entity.DataComemorativa;

/**
 * Calcula em que dia cada data comemorativa cai num ano (RF43). O ERP decide QUANDO; a SLM decide O QUÊ (RN22).
 * Classe pura, sem Spring e sem banco, para ser testada isoladamente.
 */
public final class CalculadoraDatas {

	private CalculadoraDatas() {
	}

	/** Data da comemoração no ano informado, conforme a regra cadastrada. */
	public static LocalDate ocorrencia(DataComemorativa data, int ano) {
		return switch (data.getTipoRegra()) {
			case FIXA -> fixa(data.getDia(), data.getMes(), ano);
			case N_ESIMO_DIA_SEMANA ->
				nEsimoDiaSemana(data.getOrdemSemana(), DayOfWeek.of(data.getDiaSemana()), data.getMes(), ano);
			case PASCOA -> pascoa(ano);
			case CARNAVAL -> carnaval(ano);
			case BLACK_FRIDAY -> blackFriday(ano);
		};
	}

	/** Próxima ocorrência a partir de "hoje" (inclusive): a deste ano, ou a do ano seguinte se já passou. */
	public static LocalDate proximaOcorrencia(DataComemorativa data, LocalDate hoje) {
		LocalDate desteAno = ocorrencia(data, hoje.getYear());
		return desteAno.isBefore(hoje) ? ocorrencia(data, hoje.getYear() + 1) : desteAno;
	}

	/** Dia e mês fixos. 29/02 em ano não bissexto vira 28/02 (o último dia possível do mês). */
	public static LocalDate fixa(int dia, int mes, int ano) {
		YearMonth anoMes = YearMonth.of(ano, mes);
		return anoMes.atDay(Math.min(dia, anoMes.lengthOfMonth()));
	}

	/**
	 * O "ordem"-ésimo dia da semana do mês (ex.: 2º domingo de maio). Se o mês não tiver a 5ª ocorrência,
	 * usa a última (a 4ª).
	 */
	public static LocalDate nEsimoDiaSemana(int ordem, DayOfWeek diaSemana, int mes, int ano) {
		LocalDate primeira = LocalDate.of(ano, mes, 1).with(TemporalAdjusters.firstInMonth(diaSemana));
		LocalDate data = primeira.plusWeeks(ordem - 1L);
		return data.getMonthValue() == mes ? data : data.minusWeeks(1);
	}

	/** Domingo de Páscoa pelo algoritmo de Meeus/Jones/Butcher (calendário gregoriano; divisões inteiras). */
	public static LocalDate pascoa(int ano) {
		int a = ano % 19, b = ano / 100, c = ano % 100, d = b / 4, e = b % 4;
		int f = (b + 8) / 25, g = (b - f + 1) / 3;
		int h = (19 * a + b - d - g + 15) % 30;
		int i = c / 4, k = c % 4;
		int l = (32 + 2 * e + 2 * i - h - k) % 7;
		int m = (a + 11 * h + 22 * l) / 451;
		int mes = (h + l - 7 * m + 114) / 31;
		int dia = ((h + l - 7 * m + 114) % 31) + 1;
		return LocalDate.of(ano, mes, dia);
	}

	/** Terça-feira de Carnaval: 47 dias antes da Páscoa. */
	public static LocalDate carnaval(int ano) {
		return pascoa(ano).minusDays(47);
	}

	/** Black Friday: o dia seguinte à 4ª quinta-feira de novembro (Ação de Graças nos EUA). */
	public static LocalDate blackFriday(int ano) {
		return nEsimoDiaSemana(4, DayOfWeek.THURSDAY, 11, ano).plusDays(1);
	}

}
