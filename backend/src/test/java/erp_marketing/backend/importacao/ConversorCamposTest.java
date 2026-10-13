package erp_marketing.backend.importacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.cliente.entity.Genero;
import erp_marketing.backend.importacao.service.ConversorCampos;
import erp_marketing.backend.importacao.service.ConversorCampos.CampoInvalidoException;
import erp_marketing.backend.venda.entity.CanalVenda;

class ConversorCamposTest {

	@Test
	void decimalAceitaVirgulaPontoDeMilharEPontoDecimal() {
		assertThat(ConversorCampos.decimal("149,90")).isEqualByComparingTo("149.90");
		assertThat(ConversorCampos.decimal("1.234,50")).isEqualByComparingTo("1234.50");
		assertThat(ConversorCampos.decimal("1234.5")).isEqualByComparingTo("1234.5");
		assertThat(ConversorCampos.decimal("R$ 10")).isEqualByComparingTo(BigDecimal.TEN);
	}

	@Test
	void decimalRecusaTextoEMaisDeDuasCasas() {
		assertThatThrownBy(() -> ConversorCampos.decimal("abc")).isInstanceOf(CampoInvalidoException.class)
				.hasMessageContaining("não é um número válido");
		assertThatThrownBy(() -> ConversorCampos.decimal("10,999")).hasMessageContaining("2 casas decimais");
	}

	@Test
	void dataNoFormatoBrasileiroEIsoERecusaDataInexistente() {
		assertThat(ConversorCampos.data("25/12/2026")).isEqualTo(LocalDate.of(2026, 12, 25));
		assertThat(ConversorCampos.data("2026-12-25")).isEqualTo(LocalDate.of(2026, 12, 25));
		assertThatThrownBy(() -> ConversorCampos.data("31/02/2026")).hasMessageContaining("Data inválida");
	}

	@Test
	void dataHoraComESemSegundos() {
		assertThat(ConversorCampos.dataHora("05/09/2026 14:30")).isEqualTo(LocalDateTime.of(2026, 9, 5, 14, 30));
		assertThat(ConversorCampos.dataHora("05/09/2026 14:30:15"))
				.isEqualTo(LocalDateTime.of(2026, 9, 5, 14, 30, 15));
		assertThatThrownBy(() -> ConversorCampos.dataHora("05/09/2026")).hasMessageContaining("dd/mm/aaaa hh:mm");
	}

	@Test
	void opcaoIgnoraAcentosMaiusculasEAceitaApelidos() {
		assertThat(ConversorCampos.opcao("balcão", CanalVenda.class, Map.of())).isEqualTo(CanalVenda.BALCAO);
		assertThat(ConversorCampos.opcao("Online", CanalVenda.class, Map.of())).isEqualTo(CanalVenda.ONLINE);
		assertThat(ConversorCampos.opcao("prefiro não informar", Genero.class,
				Map.of("PREFIRO_NAO_INFORMAR", Genero.NAO_INFORMADO))).isEqualTo(Genero.NAO_INFORMADO);
	}

	@Test
	void opcaoInvalidaListaAsOpcoesValidas() {
		assertThatThrownBy(() -> ConversorCampos.opcao("telefone", CanalVenda.class, Map.of()))
				.hasMessageContaining("Use: BALCAO, ONLINE");
	}

	@Test
	void normalizarEDocumento() {
		assertThat(ConversorCampos.normalizar("  Calçados   Femininos ")).isEqualTo("calcados femininos");
		assertThat(ConversorCampos.documento("529.982.247-25")).isEqualTo("52998224725");
		assertThat(ConversorCampos.documento("12.abc.345/01de-35")).isEqualTo("12ABC34501DE35");
	}

}
