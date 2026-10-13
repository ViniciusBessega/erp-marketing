package erp_marketing.backend.venda.entity;

import erp_marketing.backend.loja.entity.TipoLoja;

/** Canal da venda (RF31). Valores idênticos ao CHECK ck_venda_canal. */
public enum CanalVenda {
	BALCAO,
	ONLINE;

	/**
	 * RN16: o canal precisa ser compatível com o tipo da loja.
	 * Balcão só em loja com endereço físico (física ou mista); online só em loja que vende online (online ou mista).
	 */
	public boolean permitidoEm(TipoLoja tipo) {
		return this == BALCAO ? tipo.temEnderecoFisico() : tipo.vendeOnline();
	}
}
