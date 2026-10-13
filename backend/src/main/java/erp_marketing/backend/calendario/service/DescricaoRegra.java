package erp_marketing.backend.calendario.service;

import erp_marketing.backend.calendario.entity.DataComemorativa;

/** Regra da data comemorativa em português, para a tela (ex.: "2º domingo de maio"). */
public final class DescricaoRegra {

	private static final String[] MESES = { "", "janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho",
			"agosto", "setembro", "outubro", "novembro", "dezembro" };

	/** Índice = dia da semana ISO (1 = segunda ... 7 = domingo). */
	private static final String[] DIAS_SEMANA = { "", "segunda-feira", "terça-feira", "quarta-feira",
			"quinta-feira", "sexta-feira", "sábado", "domingo" };

	private DescricaoRegra() {
	}

	public static String de(DataComemorativa d) {
		return switch (d.getTipoRegra()) {
			case FIXA -> "Todo dia %d de %s".formatted(d.getDia(), MESES[d.getMes()]);
			case N_ESIMO_DIA_SEMANA -> "%s %s de %s".formatted(ordem(d.getOrdemSemana()),
					DIAS_SEMANA[d.getDiaSemana()], MESES[d.getMes()]);
			case PASCOA -> "Domingo de Páscoa (calculado a cada ano)";
			case CARNAVAL -> "Terça-feira de Carnaval (47 dias antes da Páscoa)";
			case BLACK_FRIDAY -> "Dia seguinte à 4ª quinta-feira de novembro";
		};
	}

	/** 2 → "2º"; 5 → "Último" (a 5ª ocorrência vira a última quando o mês não a tem). */
	private static String ordem(int ordem) {
		return ordem == 5 ? "Último(a)" : ordem + "º";
	}

}
