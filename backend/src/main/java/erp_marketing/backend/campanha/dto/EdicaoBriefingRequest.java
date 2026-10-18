package erp_marketing.backend.campanha.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Textos do briefing que o Administrador pode corrigir antes de a campanha ir para a IA externa. Produto, rede
 * e formato não mudam aqui (rede e formato mudam gerando de novo); a justificativa e o aviso sobre os dados são
 * a explicação da IA interna e ficam como ela escreveu. O letreiro (tituloImagem) é o texto que a IA externa
 * escreve na imagem.
 */
public record EdicaoBriefingRequest(
		@NotBlank(message = "Informe o público.") @Size(max = 500, message = "O público pode ter até 500 caracteres.") String publico,
		@NotBlank(message = "Informe o objetivo.") @Size(max = 500, message = "O objetivo pode ter até 500 caracteres.") String objetivo,
		@NotBlank(message = "Informe o tom de voz.") @Size(max = 500, message = "O tom de voz pode ter até 500 caracteres.") String tomVoz,
		@NotBlank(message = "Informe a mensagem principal.") @Size(max = 500, message = "A mensagem principal pode ter até 500 caracteres.") String mensagemPrincipal,
		@NotBlank(message = "Informe a chamada para ação.") @Size(max = 500, message = "A chamada para ação pode ter até 500 caracteres.") String chamadaParaAcao,
		@NotBlank(message = "Informe a descrição da imagem.") @Size(max = 1000, message = "A descrição da imagem pode ter até 1000 caracteres.") String promptImagem,
		// Opcional: em branco, a imagem sai sem letreiro
		@Size(max = 80, message = "O letreiro da imagem pode ter até 80 caracteres.") String tituloImagem) {
}
