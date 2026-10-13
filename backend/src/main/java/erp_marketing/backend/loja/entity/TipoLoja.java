package erp_marketing.backend.loja.entity;

/** Tipo da loja (RF13). Valores idênticos ao CHECK ck_loja_tipo. */
public enum TipoLoja {
	FISICA,
	ONLINE,
	MISTA;

	/** Loja física ou mista: tem endereço e horário (RN01). */
	public boolean temEnderecoFisico() {
		return this != ONLINE;
	}

	/** Loja online ou mista: precisa de ao menos uma plataforma (RN01). */
	public boolean vendeOnline() {
		return this != FISICA;
	}
}
