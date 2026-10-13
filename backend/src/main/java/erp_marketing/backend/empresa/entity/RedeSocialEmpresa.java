package erp_marketing.backend.empresa.entity;

/**
 * Redes sociais da empresa (RF07). Valores idênticos ao CHECK ck_rede_social_rede.
 * Para Instagram, Facebook e TikTok o usuário informa só o perfil (@usuario) e o link é montado
 * a partir do prefixo abaixo. Para OUTRA não há padrão: o usuário informa o link completo.
 */
public enum RedeSocialEmpresa {
	INSTAGRAM("https://www.instagram.com/"),
	FACEBOOK("https://www.facebook.com/"),
	TIKTOK("https://www.tiktok.com/@"),
	OUTRA(null);

	private final String prefixoLink;

	RedeSocialEmpresa(String prefixoLink) {
		this.prefixoLink = prefixoLink;
	}

	/** true quando o endereço gravado é um perfil (@usuario); false quando é um link completo. */
	public boolean usaPerfil() {
		return prefixoLink != null;
	}

	/** Link da página da empresa na rede, a partir do endereço gravado (@usuario ou link). */
	public String link(String endereco) {
		return usaPerfil() ? prefixoLink + endereco.replaceFirst("^@", "") : endereco;
	}
}
