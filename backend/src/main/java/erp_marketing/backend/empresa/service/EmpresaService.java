package erp_marketing.backend.empresa.service;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.imagem.ValidadorImagem;
import erp_marketing.backend.comum.imagem.ValidadorImagem.ImagemValidada;
import erp_marketing.backend.empresa.dto.CorDto;
import erp_marketing.backend.empresa.dto.EmpresaDadosRequest;
import erp_marketing.backend.empresa.dto.EmpresaResponse;
import erp_marketing.backend.empresa.dto.IdentidadeVisualRequest;
import erp_marketing.backend.empresa.dto.RedeSocialDto;
import erp_marketing.backend.empresa.dto.TermoProibidoResponse;
import erp_marketing.backend.empresa.entity.CorMarca;
import erp_marketing.backend.empresa.entity.Empresa;
import erp_marketing.backend.empresa.entity.EmpresaRedeSocial;
import erp_marketing.backend.empresa.entity.PapelCor;
import erp_marketing.backend.empresa.entity.RedeSocialEmpresa;
import erp_marketing.backend.empresa.entity.TermoProibido;
import erp_marketing.backend.empresa.entity.VarianteLogo;
import erp_marketing.backend.empresa.repository.EmpresaRepository;
import erp_marketing.backend.empresa.repository.TermoProibidoRepository;

/** Dados da empresa (RF07), logo (RF08), cores (RF09), tom de voz, slogan e termos proibidos (RF10). */
@Service
public class EmpresaService {

	/** Nome de perfil aceito pelas três redes: letras, números, ponto e sublinhado. */
	private static final Pattern PERFIL_REDE_SOCIAL = Pattern.compile("^[A-Za-z0-9._]{1,50}$");

	private final EmpresaRepository empresaRepository;
	private final TermoProibidoRepository termoProibidoRepository;
	private final ValidadorImagem validadorImagem;

	public EmpresaService(EmpresaRepository empresaRepository, TermoProibidoRepository termoProibidoRepository,
			ValidadorImagem validadorImagem) {
		this.empresaRepository = empresaRepository;
		this.termoProibidoRepository = termoProibidoRepository;
		this.validadorImagem = validadorImagem;
	}

	/** Logo já validado, pronto para ser devolvido com o Content-Type correto. */
	public record Logo(byte[] bytes, String mime) {
	}

	/** Vazio enquanto a empresa ainda não foi cadastrada. */
	@Transactional(readOnly = true)
	public Optional<EmpresaResponse> consultar() {
		return empresaRepository.findById(Empresa.ID_UNICO).map(EmpresaResponse::de);
	}

	/** Salva os dados da empresa; no primeiro salvamento cria o registro único com id 1. */
	@Transactional
	public EmpresaResponse salvarDados(EmpresaDadosRequest request) {
		Empresa empresa = empresaRepository.findById(Empresa.ID_UNICO).orElseGet(() -> {
			Empresa nova = new Empresa();
			nova.setId(Empresa.ID_UNICO);
			return nova;
		});
		empresa.setNome(request.nome().trim());
		empresa.setSegmento(textoOuNulo(request.segmento()));
		empresa.setDescricao(textoOuNulo(request.descricao()));
		empresa.setPublicoAlvo(textoOuNulo(request.publicoAlvo()));

		// Substitui a lista inteira: o orphanRemoval apaga as redes que saíram
		empresa.getRedesSociais().clear();
		for (RedeSocialDto dto : listaOuVazia(request.redesSociais())) {
			EmpresaRedeSocial rede = new EmpresaRedeSocial();
			rede.setEmpresa(empresa);
			rede.setRede(dto.rede());
			rede.setEndereco(normalizarEndereco(dto.rede(), dto.endereco()));
			empresa.getRedesSociais().add(rede);
		}
		return EmpresaResponse.de(empresaRepository.save(empresa));
	}

	@Transactional
	public EmpresaResponse salvarIdentidadeVisual(IdentidadeVisualRequest request) {
		Empresa empresa = obterExistente();
		empresa.setSlogan(textoOuNulo(request.slogan()));
		empresa.setTomVoz(request.tomVoz());
		empresa.setTomVozDescricao(textoOuNulo(request.tomVozDescricao()));

		// Uma cor por papel (primária, secundária, destaque), cada uma opcional
		List<CorDto> cores = listaOuVazia(request.cores());
		Set<PapelCor> papeis = EnumSet.noneOf(PapelCor.class);
		for (CorDto dto : cores) {
			if (!papeis.add(dto.papel())) {
				throw new NegocioException("Informe no máximo uma cor para cada papel (primária, secundária e destaque).");
			}
		}
		empresa.getCores().clear();
		for (CorDto dto : cores) {
			CorMarca cor = new CorMarca();
			cor.setEmpresa(empresa);
			cor.setPapel(dto.papel());
			cor.setHex(dto.hex().toUpperCase());
			empresa.getCores().add(cor);
		}
		empresaRepository.flush();
		return EmpresaResponse.de(empresa);
	}

	@Transactional
	public TermoProibidoResponse adicionarTermo(String termo) {
		if (!empresaRepository.existsById(Empresa.ID_UNICO)) {
			throw empresaNaoCadastrada();
		}
		TermoProibido novo = new TermoProibido();
		novo.setEmpresa(empresaRepository.getReferenceById(Empresa.ID_UNICO));
		novo.setTermo(termo.trim());
		// saveAndFlush: um termo repetido (mesmo com outra caixa) viola uk_termo_proibido_termo aqui
		return TermoProibidoResponse.de(termoProibidoRepository.saveAndFlush(novo));
	}

	@Transactional
	public void removerTermo(Long id) {
		TermoProibido termo = termoProibidoRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Termo proibido " + id + " não encontrado."));
		termoProibidoRepository.delete(termo);
	}

	/** Grava o logo principal ou o alternativo (em outra cor). */
	@Transactional
	public void salvarLogo(MultipartFile arquivo, VarianteLogo variante) {
		Empresa empresa = obterExistente();
		ImagemValidada imagem = validadorImagem.validar(arquivo);
		if (variante == VarianteLogo.ALTERNATIVO) {
			empresa.setLogoAlternativo(imagem.bytes());
			empresa.setLogoAlternativoMime(imagem.mime());
		} else {
			empresa.setLogo(imagem.bytes());
			empresa.setLogoMime(imagem.mime());
		}
	}

	@Transactional(readOnly = true)
	public Logo obterLogo(VarianteLogo variante) {
		Empresa empresa = empresaRepository.findById(Empresa.ID_UNICO)
				.filter(e -> e.logo(variante) != null)
				.orElseThrow(() -> new RecursoNaoEncontradoException(variante == VarianteLogo.ALTERNATIVO
						? "A empresa não possui logo alternativo cadastrado."
						: "A empresa não possui logo cadastrado."));
		return variante == VarianteLogo.ALTERNATIVO
				? new Logo(empresa.getLogoAlternativo(), empresa.getLogoAlternativoMime())
				: new Logo(empresa.getLogo(), empresa.getLogoMime());
	}

	@Transactional
	public void removerLogo(VarianteLogo variante) {
		Empresa empresa = obterExistente();
		if (variante == VarianteLogo.ALTERNATIVO) {
			empresa.setLogoAlternativo(null);
			empresa.setLogoAlternativoMime(null);
		} else {
			empresa.setLogo(null);
			empresa.setLogoMime(null);
		}
	}

	private Empresa obterExistente() {
		return empresaRepository.findById(Empresa.ID_UNICO).orElseThrow(EmpresaService::empresaNaoCadastrada);
	}

	private static NegocioException empresaNaoCadastrada() {
		return new NegocioException("Cadastre primeiro os dados da empresa (menu Dados da empresa).");
	}

	/**
	 * Instagram, Facebook e TikTok: grava só o perfil, sempre no formato "@usuario" (o @ é acrescentado
	 * se o usuário não digitar). OUTRA: exige o link completo, porque não há padrão para montá-lo.
	 */
	static String normalizarEndereco(RedeSocialEmpresa rede, String endereco) {
		String texto = endereco.trim();
		if (rede.usaPerfil()) {
			String perfil = texto.startsWith("@") ? texto.substring(1) : texto;
			if (!PERFIL_REDE_SOCIAL.matcher(perfil).matches()) {
				throw new NegocioException("Em " + nomeDaRede(rede) + ", informe só o nome do perfil, "
						+ "por exemplo @lojaexemplo (letras, números, ponto e sublinhado), e não o link.");
			}
			return "@" + perfil;
		}
		if (!texto.matches("^https?://\\S+$")) {
			throw new NegocioException("Para outras redes, informe o link completo, começando com https://");
		}
		return texto;
	}

	private static String nomeDaRede(RedeSocialEmpresa rede) {
		return switch (rede) {
			case INSTAGRAM -> "Instagram";
			case FACEBOOK -> "Facebook";
			case TIKTOK -> "TikTok";
			case OUTRA -> "outras redes";
		};
	}

	private static String textoOuNulo(String texto) {
		return texto == null || texto.isBlank() ? null : texto.trim();
	}

	private static <T> List<T> listaOuVazia(List<T> lista) {
		return lista == null ? List.of() : lista;
	}

}
