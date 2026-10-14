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
			Map.entry("fk_importacao_usuario", "Este usuário possui importações registradas e não pode ser excluído."),
			Map.entry("ck_importacao_linhas", "Contagem de linhas da importação inválida."),
			Map.entry("ck_importacao_desfeita", "Só uma importação descartada pode ter data de desfeita."),
			// loja e plataformas
			Map.entry("ck_loja_tipo", "Tipo de loja inválido."),
			Map.entry("ck_loja_cep", "O CEP deve ter 8 dígitos."),
			Map.entry("ck_loja_uf", "A UF deve ter 2 letras maiúsculas, ex.: RS."),
			Map.entry("ck_loja_endereco", "Loja física ou mista exige CEP, logradouro, número, cidade, UF e horário de funcionamento."),
			Map.entry("fk_plataforma_loja", "A loja tem plataformas cadastradas e não pode ser excluída."),
			Map.entry("fk_usuario_loja_loja", "Loja inexistente."),
			// categorias
			Map.entry("ck_categoria_nivel", "As categorias podem ter no máximo 3 níveis."),
			Map.entry("ck_categoria_raiz", "Só a categoria raiz pode ficar sem categoria pai."),
			Map.entry("fk_categoria_pai", "A categoria tem subcategorias e não pode ser excluída. Desative-a."),
			// produtos e imagens
			Map.entry("ck_produto_preco", "O preço deve ser maior que zero."),
			Map.entry("ck_produto_promocao", "Promoção inválida: informe preço promocional, início e fim juntos, "
					+ "com o preço promocional menor que o preço e o fim igual ou depois do início."),
			Map.entry("fk_produto_categoria", "A categoria tem produtos e não pode ser excluída. Desative-a."),
			Map.entry("ck_produto_imagem_mime", "A imagem deve ser JPEG, PNG ou WebP."),
			Map.entry("uk_produto_imagem_principal", "O produto já tem uma imagem principal."),
			// estoque e movimentações
			Map.entry("ck_estoque_quantidade", "Saldo de estoque insuficiente: o saldo não pode ficar negativo."),
			Map.entry("ck_estoque_minimo", "O estoque mínimo não pode ser negativo."),
			Map.entry("fk_estoque_produto", "O produto tem estoque registrado e não pode ser excluído. Desative-o."),
			Map.entry("fk_estoque_loja", "A loja tem estoque registrado e não pode ser excluída. Desative-a."),
			Map.entry("fk_movimentacao_estoque", "Não existe estoque deste produto nesta loja."),
			Map.entry("ck_movimentacao_tipo", "Tipo de movimentação inválido."),
			Map.entry("ck_movimentacao_quantidade", "A quantidade da movimentação não pode ser zero."),
			Map.entry("ck_movimentacao_sinal", "O sinal da quantidade não combina com o tipo da movimentação."),
			Map.entry("ck_movimentacao_venda", "Movimentação de venda ou cancelamento precisa da venda de origem."),
			Map.entry("fk_movimentacao_venda", "A venda tem movimentações de estoque e não pode ser excluída."),
			// clientes e consentimento LGPD
			Map.entry("uk_cliente_cpf", "Já existe um cliente com este CPF."),
			Map.entry("ck_cliente_cpf", "O CPF deve ter 11 dígitos."),
			Map.entry("ck_cliente_uf", "A UF deve ter 2 letras maiúsculas, ex.: RS."),
			Map.entry("ck_cliente_genero", "Gênero inválido."),
			Map.entry("ck_cliente_anonimizado", "Cliente anonimizado precisa da data da anonimização."),
			Map.entry("ck_cliente_tipo_pessoa", "Tipo de cliente inválido: use pessoa física ou empresa."),
			Map.entry("uk_cliente_cnpj", "Já existe um cliente com este CNPJ."),
			Map.entry("ck_cliente_cnpj", "O CNPJ deve ter 14 caracteres (12 letras ou números e 2 dígitos)."),
			Map.entry("ck_cliente_pessoa", "Empresa exige CNPJ e não tem CPF, nascimento nem gênero; "
					+ "pessoa física não tem CNPJ, inscrição estadual nem nome fantasia."),
			Map.entry("uk_consentimento_ativo", "Este cliente já tem um consentimento ativo."),
			Map.entry("ck_consentimento_datas", "A revogação não pode ser anterior ao aceite."),
			Map.entry("fk_consentimento_cliente", "O cliente tem consentimentos registrados e não pode ser excluído. Desative-o."),
			// vendas e itens
			Map.entry("fk_venda_loja", "Loja inexistente ou com vendas registradas."),
			Map.entry("fk_venda_cliente", "O cliente tem vendas registradas e não pode ser excluído. Desative-o."),
			Map.entry("fk_venda_plataforma", "A plataforma escolhida não pertence à loja da venda."),
			Map.entry("ck_venda_canal", "Canal de venda inválido."),
			Map.entry("ck_venda_canal_plataforma", "Venda online exige a plataforma; venda no balcão não tem plataforma."),
			Map.entry("ck_venda_forma_pagamento", "Forma de pagamento inválida."),
			Map.entry("ck_venda_total", "O total da venda não pode ser negativo."),
			Map.entry("ck_venda_status", "Situação da venda inválida."),
			Map.entry("ck_venda_cancelamento", "Venda cancelada precisa da data e de quem cancelou."),
			Map.entry("uk_venda_codigo_importacao", "Já existe uma venda importada com este código."),
			Map.entry("fk_item_venda_produto", "O produto tem vendas registradas e não pode ser excluído. Desative-o."),
			Map.entry("ck_item_venda_quantidade", "A quantidade do item deve ser maior que zero."),
			Map.entry("ck_item_venda_preco", "O preço unitário não pode ser negativo."),
			Map.entry("ck_item_venda_desconto", "O desconto do item não pode ser negativo nem maior que o valor da linha."),
			// datas comemorativas
			Map.entry("ck_data_comemorativa_tipo", "Tipo de regra da data comemorativa inválido."),
			Map.entry("ck_data_comemorativa_dia", "O dia deve ser de 1 a 31."),
			Map.entry("ck_data_comemorativa_mes", "O mês deve ser de 1 a 12."),
			Map.entry("ck_data_comemorativa_ordem", "A ordem da semana deve ser de 1 a 5."),
			Map.entry("ck_data_comemorativa_dia_semana", "O dia da semana deve ser de 1 (segunda) a 7 (domingo)."),
			Map.entry("ck_data_comemorativa_antecedencia", "A antecedência deve ser maior que zero."),
			Map.entry("ck_data_comemorativa_regra", "Data fixa usa dia e mês; n-ésimo dia da semana usa ordem, dia da semana e mês; "
					+ "Páscoa, Carnaval e Black Friday não usam nenhum desses campos."),
			Map.entry("fk_campanha_data", "A data comemorativa tem campanhas e não pode ser excluída. Desative-a."),
			// campanhas e SLM
			Map.entry("fk_campanha_produto", "O produto tem campanhas e não pode ser excluído. Desative-o."),
			Map.entry("fk_campanha_loja", "A loja tem campanhas e não pode ser excluída. Desative-a."),
			Map.entry("ck_campanha_canal_alvo", "Canal-alvo inválido."),
			Map.entry("ck_campanha_rede_social", "Rede social inválida: use Instagram ou Facebook."),
			Map.entry("ck_campanha_formato", "Formato inválido: use feed ou stories."),
			Map.entry("ck_campanha_origem_data", "Campanha de data comemorativa precisa da data comemorativa."),
			Map.entry("ck_comparacao_repeticoes", "As repetições vão de 1 a 10."),
			Map.entry("ck_comparacao_temperatura", "A temperatura vai de 0 a 2."),
			Map.entry("ck_resultado_notas", "As notas vão de 1 a 5."),
			Map.entry("uk_resultado_comparacao_execucao", "Esta execução da comparação já foi registrada.")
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
