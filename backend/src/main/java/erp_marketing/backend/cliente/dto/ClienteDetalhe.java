package erp_marketing.backend.cliente.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.cliente.entity.Cliente;
import erp_marketing.backend.cliente.entity.Genero;
import erp_marketing.backend.cliente.entity.TipoPessoa;

/** Cliente com o histórico de consentimentos LGPD (sempre vazio para empresa). */
public record ClienteDetalhe(Long id, TipoPessoa tipoPessoa, String nome, String nomeFantasia, String cpf,
		String cnpj, String inscricaoEstadual, String email, String telefone, LocalDate dataNascimento,
		Genero genero, String cidade, String uf, String pais, boolean ativo, boolean anonimizado,
		LocalDateTime anonimizadoEm, LocalDateTime criadoEm, boolean consentimentoAtivo,
		List<ConsentimentoResponse> consentimentos) {

	public static ClienteDetalhe de(Cliente c, List<ConsentimentoResponse> consentimentos) {
		boolean ativo = consentimentos.stream().anyMatch(ConsentimentoResponse::ativo);
		return new ClienteDetalhe(c.getId(), c.getTipoPessoa(), c.getNome(), c.getNomeFantasia(), c.getCpf(),
				c.getCnpj(), c.getInscricaoEstadual(), c.getEmail(), c.getTelefone(), c.getDataNascimento(),
				c.getGenero(), c.getCidade(), c.getUf(), c.getPais(), c.isAtivo(), c.isAnonimizado(),
				c.getAnonimizadoEm(), c.getCriadoEm(), ativo, consentimentos);
	}

}
