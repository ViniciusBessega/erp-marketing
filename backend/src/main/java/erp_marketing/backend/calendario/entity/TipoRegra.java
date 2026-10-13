package erp_marketing.backend.calendario.entity;

/** Como a data comemorativa é calculada a cada ano (RF43). Valores iguais aos do CHECK ck_data_comemorativa_tipo. */
public enum TipoRegra {

	/** Mesmo dia e mês todo ano (ex.: Natal, 25/12). */
	FIXA,
	/** N-ésimo dia da semana do mês (ex.: Dia das Mães, 2º domingo de maio). */
	N_ESIMO_DIA_SEMANA,
	/** Domingo de Páscoa, pelo algoritmo de Meeus/Jones/Butcher. */
	PASCOA,
	/** Terça-feira de Carnaval: Páscoa − 47 dias. */
	CARNAVAL,
	/** Dia seguinte à 4ª quinta-feira de novembro. */
	BLACK_FRIDAY

}
