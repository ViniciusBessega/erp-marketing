package erp_marketing.backend.cliente.dto;

import erp_marketing.backend.cliente.entity.TipoPessoa;

/** Linha da listagem de clientes. "nome" é a razão social quando o cliente é empresa. */
public record ClienteResumo(Long id, TipoPessoa tipoPessoa, String nome, String nomeFantasia, String cpf, String cnpj,
		String email, String telefone, String cidade, String uf, boolean ativo, boolean anonimizado,
		boolean consentimentoAtivo) {
}
