package erp_marketing.backend.empresa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.empresa.entity.RedeSocialEmpresa;

/** Formato do endereço das redes sociais: perfil @usuario nas redes conhecidas, link completo em OUTRA. */
class RedeSocialEnderecoTest {

	@Test
	void perfilSemArrobaGanhaArroba() {
		assertThat(EmpresaService.normalizarEndereco(RedeSocialEmpresa.INSTAGRAM, " loja.exemplo_1 "))
				.isEqualTo("@loja.exemplo_1");
		assertThat(EmpresaService.normalizarEndereco(RedeSocialEmpresa.TIKTOK, "@lojaexemplo"))
				.isEqualTo("@lojaexemplo");
	}

	@Test
	void linkNoLugarDoPerfilEhRecusado() {
		assertThatThrownBy(() -> EmpresaService.normalizarEndereco(RedeSocialEmpresa.FACEBOOK,
				"https://facebook.com/lojaexemplo"))
				.isInstanceOf(NegocioException.class)
				.hasMessageContaining("informe só o nome do perfil");
	}

	@Test
	void outraRedeExigeLinkCompleto() {
		assertThat(EmpresaService.normalizarEndereco(RedeSocialEmpresa.OUTRA, "https://br.pinterest.com/loja"))
				.isEqualTo("https://br.pinterest.com/loja");
		assertThatThrownBy(() -> EmpresaService.normalizarEndereco(RedeSocialEmpresa.OUTRA, "@loja"))
				.isInstanceOf(NegocioException.class)
				.hasMessageContaining("link completo");
	}

	@Test
	void linkEhMontadoAPartirDoPerfil() {
		assertThat(RedeSocialEmpresa.INSTAGRAM.link("@lojaexemplo")).isEqualTo("https://www.instagram.com/lojaexemplo");
		assertThat(RedeSocialEmpresa.FACEBOOK.link("@lojaexemplo")).isEqualTo("https://www.facebook.com/lojaexemplo");
		assertThat(RedeSocialEmpresa.TIKTOK.link("@lojaexemplo")).isEqualTo("https://www.tiktok.com/@lojaexemplo");
		assertThat(RedeSocialEmpresa.OUTRA.link("https://site.com/loja")).isEqualTo("https://site.com/loja");
	}

}
