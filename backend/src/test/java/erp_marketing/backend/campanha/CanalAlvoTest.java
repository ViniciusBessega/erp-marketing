package erp_marketing.backend.campanha;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.loja.entity.TipoLoja;

/** RN02: canal-alvo da campanha × tipo da loja. */
class CanalAlvoTest {

	@Test
	void lojaFisicaSoAceitaBalcao() {
		assertThat(CanalAlvo.BALCAO.permitidoEm(TipoLoja.FISICA)).isTrue();
		assertThat(CanalAlvo.ONLINE.permitidoEm(TipoLoja.FISICA)).isFalse();
		assertThat(CanalAlvo.AMBOS.permitidoEm(TipoLoja.FISICA)).isFalse();
	}

	@Test
	void lojaOnlineSoAceitaOnline() {
		assertThat(CanalAlvo.BALCAO.permitidoEm(TipoLoja.ONLINE)).isFalse();
		assertThat(CanalAlvo.ONLINE.permitidoEm(TipoLoja.ONLINE)).isTrue();
		assertThat(CanalAlvo.AMBOS.permitidoEm(TipoLoja.ONLINE)).isFalse();
	}

	@Test
	void lojaMistaAceitaOsTres() {
		assertThat(CanalAlvo.BALCAO.permitidoEm(TipoLoja.MISTA)).isTrue();
		assertThat(CanalAlvo.ONLINE.permitidoEm(TipoLoja.MISTA)).isTrue();
		assertThat(CanalAlvo.AMBOS.permitidoEm(TipoLoja.MISTA)).isTrue();
	}

	@Test
	void canalPadraoSegueOTipoDaLoja() {
		assertThat(CanalAlvo.padraoPara(TipoLoja.FISICA)).isEqualTo(CanalAlvo.BALCAO);
		assertThat(CanalAlvo.padraoPara(TipoLoja.ONLINE)).isEqualTo(CanalAlvo.ONLINE);
		assertThat(CanalAlvo.padraoPara(TipoLoja.MISTA)).isEqualTo(CanalAlvo.AMBOS);
	}

}
