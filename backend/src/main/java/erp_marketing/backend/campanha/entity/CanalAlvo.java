package erp_marketing.backend.campanha.entity;

import erp_marketing.backend.loja.entity.TipoLoja;

/** Canal-alvo da campanha (RF50). Valores idênticos ao CHECK ck_campanha_canal_alvo. */
public enum CanalAlvo {
	BALCAO,
	ONLINE,
	AMBOS;

	/**
	 * RN02 (mesma regra da venda, RN16): loja só física só faz campanha para o balcão; só online, para o online;
	 * a mista aceita balcão, online ou os dois.
	 */
	public boolean permitidoEm(TipoLoja tipo) {
		return switch (this) {
			case BALCAO -> tipo.temEnderecoFisico();
			case ONLINE -> tipo.vendeOnline();
			case AMBOS -> tipo == TipoLoja.MISTA;
		};
	}

	/** Canal usado quando ninguém escolheu (rotina das datas comemorativas): a loja mista fala dos dois. */
	public static CanalAlvo padraoPara(TipoLoja tipo) {
		return switch (tipo) {
			case FISICA -> BALCAO;
			case ONLINE -> ONLINE;
			case MISTA -> AMBOS;
		};
	}
}
