package erp_marketing.backend.analise;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.analise.service.FaixaEtaria;

/** RN06: limites das faixas etárias (idade em anos completos na data da venda). */
class FaixaEtariaTest {

	@Test
	void limitesDasFaixas() {
		assertEquals(FaixaEtaria.MENOR_DE_18, FaixaEtaria.daIdade(17));
		assertEquals(FaixaEtaria.DE_18_A_24, FaixaEtaria.daIdade(18));
		assertEquals(FaixaEtaria.DE_18_A_24, FaixaEtaria.daIdade(24));
		assertEquals(FaixaEtaria.DE_25_A_34, FaixaEtaria.daIdade(25));
		assertEquals(FaixaEtaria.DE_25_A_34, FaixaEtaria.daIdade(34));
		assertEquals(FaixaEtaria.DE_35_A_44, FaixaEtaria.daIdade(35));
		assertEquals(FaixaEtaria.DE_45_A_54, FaixaEtaria.daIdade(54));
		assertEquals(FaixaEtaria.DE_55_OU_MAIS, FaixaEtaria.daIdade(55));
		assertEquals(FaixaEtaria.DE_55_OU_MAIS, FaixaEtaria.daIdade(90));
	}

	@Test
	void semDataDeNascimentoFicaNaoInformada() {
		assertEquals(FaixaEtaria.NAO_INFORMADA, FaixaEtaria.daIdade(null));
	}

}
