package erp_marketing.backend.configuracao.service;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import erp_marketing.backend.configuracao.dto.ConfiguracaoRequest;
import erp_marketing.backend.configuracao.dto.ConfiguracaoResponse;
import erp_marketing.backend.configuracao.entity.Configuracao;
import erp_marketing.backend.configuracao.repository.ConfiguracaoRepository;

/** Parâmetros do sistema (RF06). */
@Service
public class ConfiguracaoService {

	private final ConfiguracaoRepository configuracaoRepository;
	private final boolean chaveIaExternaConfigurada;

	public ConfiguracaoService(ConfiguracaoRepository configuracaoRepository,
			@Value("${app.ia-externa.api-key}") String chaveIaExterna) {
		this.configuracaoRepository = configuracaoRepository;
		// Guarda só se existe; o valor da chave não fica neste serviço
		this.chaveIaExternaConfigurada = StringUtils.hasText(chaveIaExterna);
	}

	@Transactional(readOnly = true)
	public ConfiguracaoResponse consultar() {
		return ConfiguracaoResponse.de(obter(), chaveIaExternaConfigurada);
	}

	@Transactional
	public ConfiguracaoResponse atualizar(ConfiguracaoRequest request) {
		Configuracao c = obter();
		c.setModeloSlm(request.modeloSlm().trim());
		c.setDiasProdutoParado(request.diasProdutoParado());
		c.setMinimoVendasAnalise(request.minimoVendasAnalise());
		c.setJanelaResultadoDias(request.janelaResultadoDias());
		c.setPosicaoLogo(request.posicaoLogo());
		c.setAtualizadoEm(LocalDateTime.now());
		return ConfiguracaoResponse.de(c, chaveIaExternaConfigurada);
	}

	/** Para os outros serviços (SLM, análises) lerem os parâmetros. */
	@Transactional(readOnly = true)
	public Configuracao obter() {
		return configuracaoRepository.findById(Configuracao.ID_UNICO)
				.orElseThrow(() -> new IllegalStateException(
						"Registro de configurações (id 1) não encontrado. Verifique a migration V2."));
	}

}
