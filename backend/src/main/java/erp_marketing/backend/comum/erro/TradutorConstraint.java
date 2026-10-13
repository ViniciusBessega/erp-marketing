package erp_marketing.backend.comum.erro;

import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;

/**
 * Traduz violações de constraint do banco em mensagens claras em português.
 * A constraint é identificada pelo nome dado nas migrations (ck_..., uk_..., fk_...).
 * Novas constraints usadas pelas próximas etapas devem ser acrescentadas ao mapa.
 */
public final class TradutorConstraint {

	private static final Map<String, String> MENSAGENS = Map.ofEntries(
			// usuario
			Map.entry("uk_usuario_login", "Já existe um usuário com este login."),
			Map.entry("ck_usuario_perfil", "Perfil de usuário inválido."),
			// configuracao
			Map.entry("ck_configuracao_unica", "Só pode existir um registro de configurações."),
			Map.entry("ck_configuracao_dias", "Os dias para produto parado devem ser maiores que zero."),
			Map.entry("ck_configuracao_minimo", "O mínimo de vendas para análise deve ser maior que zero."),
			Map.entry("ck_configuracao_janela", "A janela de resultado deve ser maior que zero."),
			Map.entry("ck_configuracao_logo", "Posição do logo inválida."),
			// empresa e identidade visual
			Map.entry("ck_empresa_unica", "Só pode existir um registro de empresa."),
			Map.entry("ck_empresa_tom_voz", "Tom de voz inválido."),
			Map.entry("ck_empresa_logo", "O logo e o seu tipo de arquivo devem ser informados juntos."),
			Map.entry("ck_empresa_logo_mime", "O logo deve ser uma imagem PNG, JPEG ou WebP."),
			Map.entry("ck_rede_social_rede", "Rede social inválida."),
			Map.entry("ck_cor_marca_hex", "A cor deve estar no formato hexadecimal #RRGGBB."),
			Map.entry("ck_cor_marca_papel", "Papel da cor inválido."),
			Map.entry("uk_termo_proibido_termo", "Este termo proibido já está cadastrado (maiúsculas e minúsculas não diferenciam)."),
			Map.entry("fk_rede_social_empresa", "Cadastre primeiro os dados da empresa."),
			Map.entry("fk_cor_marca_empresa", "Cadastre primeiro os dados da empresa."),
			Map.entry("fk_termo_proibido_empresa", "Cadastre primeiro os dados da empresa."),
			// importacao
			Map.entry("fk_importacao_usuario", "Este usuário possui importações registradas e não pode ser excluído.")
	);

	private TradutorConstraint() {
	}

	/** Mensagem em português para a violação, ou uma mensagem genérica se a constraint não for conhecida. */
	public static String traduzir(DataIntegrityViolationException ex) {
		String nome = nomeDaConstraint(ex);
		if (nome != null && MENSAGENS.containsKey(nome)) {
			return MENSAGENS.get(nome);
		}
		return "A operação viola uma regra de integridade dos dados"
				+ (nome != null ? " (" + nome + ")." : ".");
	}

	/** Mensagem para um nome de constraint (usado também nos testes). */
	public static String mensagemPara(String nomeConstraint) {
		return MENSAGENS.get(nomeConstraint);
	}

	/**
	 * Procura o nome da constraint na cadeia de causas: o Hibernate o extrai da mensagem do PostgreSQL.
	 * Se não encontrar, procura algum nome conhecido no texto da mensagem.
	 */
	static String nomeDaConstraint(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause()) {
			if (t instanceof org.hibernate.exception.ConstraintViolationException cve
					&& cve.getConstraintName() != null) {
				return cve.getConstraintName();
			}
		}
		String texto = String.valueOf(ex.getMessage());
		return MENSAGENS.keySet().stream().filter(texto::contains).findFirst().orElse(null);
	}

}
