package erp_marketing.backend.loja.dto;

import java.util.List;

import erp_marketing.backend.loja.entity.TipoLoja;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cadastro da loja (RF12–RF15). A lista de plataformas traz as plataformas ATIVAS:
 * as que existiam e não vierem na lista são desativadas.
 * A exigência de endereço e horário para loja física/mista é garantida pelo CHECK ck_loja_endereco.
 */
public record LojaRequest(
		@NotBlank(message = "Informe o nome da loja.") @Size(max = 120, message = "O nome deve ter até 120 caracteres.") String nome,
		@NotNull(message = "Informe o tipo da loja.") TipoLoja tipo,
		@Size(max = 9, message = "CEP inválido.") String cep,
		@Size(max = 150, message = "O logradouro deve ter até 150 caracteres.") String logradouro,
		@Size(max = 20, message = "O número deve ter até 20 caracteres.") String numero,
		@Size(max = 80, message = "O complemento deve ter até 80 caracteres.") String complemento,
		@Size(max = 80, message = "O bairro deve ter até 80 caracteres.") String bairro,
		@Size(max = 100, message = "A cidade deve ter até 100 caracteres.") String cidade,
		@Size(max = 2, message = "Informe a UF com 2 letras.") String uf,
		@Size(max = 255, message = "O horário deve ter até 255 caracteres.") String horarioFuncionamento,
		@Valid List<PlataformaRequest> plataformas) {
}
