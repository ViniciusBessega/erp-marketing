package erp_marketing.backend.venda;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.loja.entity.TipoLoja;
import erp_marketing.backend.venda.entity.CanalVenda;

/** RN16: canal da venda × tipo da loja. */
class CanalVendaTest {

	@Test
	void lojaFisicaSoAceitaBalcao() {
		assertThat(CanalVenda.BALCAO.permitidoEm(TipoLoja.FISICA)).isTrue();
		assertThat(CanalVenda.ONLINE.permitidoEm(TipoLoja.FISICA)).isFalse();
	}

	@Test
	void lojaOnlineSoAceitaOnline() {
		assertThat(CanalVenda.ONLINE.permitidoEm(TipoLoja.ONLINE)).isTrue();
		assertThat(CanalVenda.BALCAO.permitidoEm(TipoLoja.ONLINE)).isFalse();
	}

	@Test
	void lojaMistaAceitaOsDois() {
		assertThat(CanalVenda.BALCAO.permitidoEm(TipoLoja.MISTA)).isTrue();
		assertThat(CanalVenda.ONLINE.permitidoEm(TipoLoja.MISTA)).isTrue();
	}

}
