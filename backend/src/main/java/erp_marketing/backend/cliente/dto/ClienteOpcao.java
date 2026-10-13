package erp_marketing.backend.cliente.dto;

import erp_marketing.backend.cliente.entity.Cliente;
import erp_marketing.backend.cliente.entity.TipoPessoa;

/** Cliente para o campo de busca da venda e dos filtros (só ativos e não anonimizados). */
public record ClienteOpcao(Long id, TipoPessoa tipoPessoa, String nome, String nomeFantasia, String cpf, String cnpj) {

	public static ClienteOpcao de(Cliente c) {
		return new ClienteOpcao(c.getId(), c.getTipoPessoa(), c.getNome(), c.getNomeFantasia(), c.getCpf(), c.getCnpj());
	}

}
