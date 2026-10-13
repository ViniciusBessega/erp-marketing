package erp_marketing.backend.cliente.dto;

import java.time.LocalDate;

import erp_marketing.backend.cliente.entity.Genero;
import erp_marketing.backend.cliente.entity.TipoPessoa;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

/**
 * Cadastro do cliente (RF27). Tipo vazio = pessoa física.
 * Pessoa física: só o nome é obrigatório; CPF opcional. Empresa: "nome" é a razão social e o CNPJ é obrigatório;
 * inscrição estadual e nome fantasia opcionais. CPF e CNPJ podem vir com máscara: o serviço guarda sem pontuação
 * e confere os dígitos verificadores. Campos que não se aplicam ao tipo são ignorados.
 */
public record ClienteRequest(
		TipoPessoa tipoPessoa,
		@NotBlank(message = "Informe o nome ou a razão social.") @Size(max = 150, message = "O nome deve ter até 150 caracteres.") String nome,
		@Size(max = 14, message = "CPF inválido.") String cpf,
		@Size(max = 18, message = "CNPJ inválido.") String cnpj,
		@Size(max = 20, message = "A inscrição estadual deve ter até 20 caracteres.") String inscricaoEstadual,
		@Size(max = 150, message = "O nome fantasia deve ter até 150 caracteres.") String nomeFantasia,
		@Email(message = "E-mail inválido.") @Size(max = 150, message = "O e-mail deve ter até 150 caracteres.") String email,
		@Size(max = 20, message = "O telefone deve ter até 20 caracteres.") String telefone,
		@PastOrPresent(message = "A data de nascimento não pode ser futura.") LocalDate dataNascimento,
		Genero genero,
		@Size(max = 100, message = "A cidade deve ter até 100 caracteres.") String cidade,
		@Size(max = 2, message = "Informe a UF com 2 letras.") String uf,
		@Size(max = 60, message = "O país deve ter até 60 caracteres.") String pais) {
}
