package erp_marketing.backend.comum.web;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serve o front (build do React copiado para static/ pelo Dockerfile) e encaminha as rotas do SPA.
 *
 * As rotas do React (/vendas/12, /campanhas/5...) não existem como arquivo: quem as resolve é o React Router,
 * no navegador. Ao abrir um link direto ou apertar F5, o navegador pede esse caminho ao servidor; aqui, quando o
 * arquivo não existe, devolvemos o index.html e o React mostra a tela certa.
 *
 * Não encaminha caminhos da API (uma rota /api inexistente continua com erro em JSON) nem caminhos com extensão
 * (um /assets/x.js que não existe é 404 de verdade). Em desenvolvimento não há index.html em static/ e nada muda:
 * o front é servido pelo Vite.
 */
@Configuration
public class SpaConfig implements WebMvcConfigurer {

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		// "/**" tem a menor prioridade: controllers e o Swagger são atendidos antes
		registry.addResourceHandler("/**")
				.addResourceLocations("classpath:/static/")
				.resourceChain(true)
				.addResolver(new PathResourceResolver() {
					@Override
					protected Resource getResource(String caminho, Resource pasta) throws IOException {
						Resource arquivo = pasta.createRelative(caminho);
						if (arquivo.exists() && arquivo.isReadable()) {
							return arquivo;
						}
						if (caminho.startsWith("api/") || caminho.contains(".")) {
							return null; // 404
						}
						Resource index = pasta.createRelative("index.html");
						return index.exists() ? index : null;
					}
				});
	}

}
