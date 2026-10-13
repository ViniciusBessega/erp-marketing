package erp_marketing.backend.comum.erro;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class TradutorConstraintTest {

	@Test
	void traduzConstraintConhecidaPeloNomeInformadoPeloHibernate() {
		var causa = new ConstraintViolationException("violação", new SQLException("dup"), "uk_usuario_login");
		var ex = new DataIntegrityViolationException("erro", causa);

		assertThat(TradutorConstraint.traduzir(ex)).isEqualTo("Já existe um usuário com este login.");
	}

	@Test
	void encontraONomeNoTextoDaMensagemQuandoNaoHaCausaDoHibernate() {
		var ex = new DataIntegrityViolationException(
				"ERROR: new row violates check constraint \"ck_cor_marca_hex\"");

		assertThat(TradutorConstraint.traduzir(ex)).isEqualTo("A cor deve estar no formato hexadecimal #RRGGBB.");
	}

	@Test
	void constraintDesconhecidaGeraMensagemGenericaComONome() {
		var causa = new ConstraintViolationException("violação", new SQLException("x"), "ck_nova_regra");
		var ex = new DataIntegrityViolationException("erro", causa);

		assertThat(TradutorConstraint.traduzir(ex))
				.isEqualTo("A operação viola uma regra de integridade dos dados (ck_nova_regra).");
	}

}
