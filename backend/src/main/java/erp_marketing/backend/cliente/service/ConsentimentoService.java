package erp_marketing.backend.cliente.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.cliente.entity.Cliente;
import erp_marketing.backend.cliente.entity.ConsentimentoLgpd;
import erp_marketing.backend.cliente.repository.ClienteRepository;
import erp_marketing.backend.cliente.repository.ConsentimentoLgpdRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;

/**
 * Consentimento LGPD como histórico (RF28, RF29): aceite cria uma linha; revogação preenche data_revogacao;
 * novo aceite cria outra linha. Só vendas de clientes com consentimento ativo entram nas análises de "quem" (RN05).
 */
@Service
public class ConsentimentoService {

	private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	private final ConsentimentoLgpdRepository consentimentoRepository;
	private final ClienteRepository clienteRepository;
	private final UsuarioRepository usuarioRepository;

	public ConsentimentoService(ConsentimentoLgpdRepository consentimentoRepository,
			ClienteRepository clienteRepository, UsuarioRepository usuarioRepository) {
		this.consentimentoRepository = consentimentoRepository;
		this.clienteRepository = clienteRepository;
		this.usuarioRepository = usuarioRepository;
	}

	/** Registra o aceite. Recusa se já houver um ativo (o índice uk_consentimento_ativo também garante). */
	@Transactional
	public void registrarAceite(Long clienteId, LocalDateTime data) {
		Cliente cliente = clienteRepository.findById(clienteId)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Cliente " + clienteId + " não encontrado."));
		if (cliente.isEmpresa()) {
			throw new NegocioException("O consentimento LGPD só se aplica a pessoa física.");
		}
		if (cliente.isAnonimizado()) {
			throw new NegocioException("Cliente anonimizado não pode registrar consentimento.");
		}
		if (consentimentoRepository.findByClienteIdAndDataRevogacaoIsNull(clienteId).isPresent()) {
			throw new NegocioException("Este cliente já tem um consentimento ativo.");
		}
		ConsentimentoLgpd consentimento = new ConsentimentoLgpd();
		consentimento.setCliente(cliente);
		consentimento.setDataAceite(data == null ? LocalDateTime.now() : data);
		consentimento.setRegistradoPor(usuarioRepository.getReferenceById(UsuarioLogado.id()));
		consentimentoRepository.saveAndFlush(consentimento);
	}

	/** Revoga o consentimento ativo, a pedido do cliente (RF29). */
	@Transactional
	public void revogar(Long clienteId, LocalDateTime data) {
		if (!clienteRepository.existsById(clienteId)) {
			throw new RecursoNaoEncontradoException("Cliente " + clienteId + " não encontrado.");
		}
		if (!revogarSeAtivo(clienteId, data == null ? LocalDateTime.now() : data)) {
			throw new NegocioException("Este cliente não tem consentimento ativo para revogar.");
		}
	}

	/** Revoga o consentimento ativo, se houver. Usado também pela anonimização. Devolve se havia um ativo. */
	@Transactional
	public boolean revogarSeAtivo(Long clienteId, LocalDateTime data) {
		return consentimentoRepository.findByClienteIdAndDataRevogacaoIsNull(clienteId).map(ativo -> {
			if (data.isBefore(ativo.getDataAceite())) {
				throw new NegocioException("A revogação não pode ser anterior ao aceite ("
						+ ativo.getDataAceite().format(FORMATO) + ").");
			}
			ativo.setDataRevogacao(data);
			consentimentoRepository.flush();
			return true;
		}).orElse(false);
	}

}
