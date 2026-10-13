package erp_marketing.backend.calendario;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import erp_marketing.backend.calendario.entity.DataComemorativa;
import erp_marketing.backend.calendario.entity.TipoRegra;
import erp_marketing.backend.calendario.service.CalculadoraDatas;

/** RF43: cálculo das datas comemorativas, conferido com datas conhecidas. */
class CalculadoraDatasTest {

	@ParameterizedTest(name = "Páscoa de {0} = {1}")
	@CsvSource({ "1961, 1961-04-02", "2000, 2000-04-23", "2008, 2008-03-23", "2011, 2011-04-24",
			"2019, 2019-04-21", "2024, 2024-03-31", "2025, 2025-04-20", "2026, 2026-04-05", "2027, 2027-03-28",
			"2038, 2038-04-25" })
	void pascoa(int ano, LocalDate esperada) {
		assertThat(CalculadoraDatas.pascoa(ano)).isEqualTo(esperada);
	}

	@ParameterizedTest(name = "Carnaval de {0} = {1}")
	@CsvSource({ "2024, 2024-02-13", "2025, 2025-03-04", "2026, 2026-02-17", "2027, 2027-02-09" })
	void carnavalE47DiasAntesDaPascoa(int ano, LocalDate esperada) {
		assertThat(CalculadoraDatas.carnaval(ano)).isEqualTo(esperada);
		assertThat(esperada.getDayOfWeek()).isEqualTo(DayOfWeek.TUESDAY);
	}

	@ParameterizedTest(name = "Black Friday de {0} = {1}")
	@CsvSource({ "2023, 2023-11-24", "2024, 2024-11-29", "2025, 2025-11-28", "2026, 2026-11-27" })
	void blackFriday(int ano, LocalDate esperada) {
		assertThat(CalculadoraDatas.blackFriday(ano)).isEqualTo(esperada);
	}

	@Test
	void diaDasMaesEDosPais() {
		// 2º domingo de maio e de agosto
		assertThat(CalculadoraDatas.nEsimoDiaSemana(2, DayOfWeek.SUNDAY, 5, 2025)).isEqualTo("2025-05-11");
		assertThat(CalculadoraDatas.nEsimoDiaSemana(2, DayOfWeek.SUNDAY, 5, 2026)).isEqualTo("2026-05-10");
		assertThat(CalculadoraDatas.nEsimoDiaSemana(2, DayOfWeek.SUNDAY, 8, 2026)).isEqualTo("2026-08-09");
	}

	@Test
	void quintaOcorrenciaInexistenteViraAUltimaDoMes() {
		// Março de 2026 tem 5 domingos (1, 8, 15, 22, 29); fevereiro de 2026 só tem 4 (1, 8, 15, 22)
		assertThat(CalculadoraDatas.nEsimoDiaSemana(5, DayOfWeek.SUNDAY, 3, 2026)).isEqualTo("2026-03-29");
		assertThat(CalculadoraDatas.nEsimoDiaSemana(5, DayOfWeek.SUNDAY, 2, 2026)).isEqualTo("2026-02-22");
	}

	@Test
	void vinteENoveDeFevereiroEmAnoComumViraVinteEOito() {
		assertThat(CalculadoraDatas.fixa(29, 2, 2024)).isEqualTo("2024-02-29");
		assertThat(CalculadoraDatas.fixa(29, 2, 2026)).isEqualTo("2026-02-28");
	}

	@Test
	void ocorrenciaUsaARegraCadastrada() {
		DataComemorativa natal = new DataComemorativa();
		natal.setTipoRegra(TipoRegra.FIXA);
		natal.setDia((short) 25);
		natal.setMes((short) 12);
		assertThat(CalculadoraDatas.ocorrencia(natal, 2026)).isEqualTo("2026-12-25");

		DataComemorativa maes = new DataComemorativa();
		maes.setTipoRegra(TipoRegra.N_ESIMO_DIA_SEMANA);
		maes.setOrdemSemana((short) 2);
		maes.setDiaSemana((short) 7); // ISO: 7 = domingo
		maes.setMes((short) 5);
		assertThat(CalculadoraDatas.ocorrencia(maes, 2026)).isEqualTo("2026-05-10");
	}

	@Test
	void proximaOcorrenciaPulaParaOAnoSeguinteQuandoJaPassou() {
		DataComemorativa natal = new DataComemorativa();
		natal.setTipoRegra(TipoRegra.FIXA);
		natal.setDia((short) 25);
		natal.setMes((short) 12);
		assertThat(CalculadoraDatas.proximaOcorrencia(natal, LocalDate.of(2026, 12, 25))).isEqualTo("2026-12-25");
		assertThat(CalculadoraDatas.proximaOcorrencia(natal, LocalDate.of(2026, 12, 26))).isEqualTo("2027-12-25");
	}

}
