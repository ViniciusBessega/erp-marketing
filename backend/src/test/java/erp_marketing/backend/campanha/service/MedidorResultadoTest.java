package erp_marketing.backend.campanha.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.campanha.dto.ResultadoCampanhaResponse.VendasCanal;
import erp_marketing.backend.campanha.service.MedidorResultado.Janela;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.venda.entity.CanalVenda;

/** As contas do resultado que não dependem do banco: variação, janela, soma dos canais e aviso de promoção. */
class MedidorResultadoTest {

	@Test
	void variacaoPercentualComUmaCasa() {
		assertThat(MedidorResultado.variacao(new BigDecimal("29.00"), new BigDecimal("40.00")))
				.isEqualByComparingTo("37.9");
		assertThat(MedidorResultado.variacao(BigDecimal.valueOf(4), BigDecimal.valueOf(2))).isEqualByComparingTo("-50.0");
		assertThat(MedidorResultado.variacao(BigDecimal.valueOf(3), BigDecimal.valueOf(3))).isEqualByComparingTo("0");
	}

	@Test
	void semVendasAntesNaoHaPercentual() {
		assertThat(MedidorResultado.variacao(BigDecimal.ZERO, BigDecimal.TEN)).isNull();
	}

	@Test
	void janelaDeNDiasParaCadaLadoDaPublicacao() {
		LocalDateTime p = LocalDateTime.of(2026, 10, 10, 19, 30);
		Janela j = Janela.de(p, 7);
		assertThat(j.inicioAntes()).isEqualTo(LocalDateTime.of(2026, 10, 3, 19, 30));
		assertThat(j.fimDepois()).isEqualTo(LocalDateTime.of(2026, 10, 17, 19, 30));
	}

	@Test
	void somaOsCanais() {
		MedidorResultado.Totais t = MedidorResultado.somar(List.of(
				new VendasCanal(CanalVenda.BALCAO, 2, 1, new BigDecimal("19.00"), new BigDecimal("10.00")),
				new VendasCanal(CanalVenda.ONLINE, 1, 3, new BigDecimal("10.00"), new BigDecimal("30.00"))));
		assertThat(t.qtdAntes()).isEqualTo(3);
		assertThat(t.qtdDepois()).isEqualTo(4);
		assertThat(t.receitaAntes()).isEqualByComparingTo("29.00");
		assertThat(t.receitaDepois()).isEqualByComparingTo("40.00");
	}

	@Test
	void promocaoSoEmUmPeriodoGeraAviso() {
		Janela j = Janela.de(LocalDateTime.of(2026, 10, 10, 19, 30), 7); // antes 03 a 10/10, depois 10 a 17/10
		assertThat(MedidorResultado.promocaoEmUmSoPeriodo(produto(null, null), j)).isNull();
		// Só depois
		assertThat(MedidorResultado.promocaoEmUmSoPeriodo(produto("2026-10-12", "2026-10-20"), j))
				.contains("só no período depois");
		// Só antes
		assertThat(MedidorResultado.promocaoEmUmSoPeriodo(produto("2026-09-01", "2026-10-05"), j))
				.contains("só no período antes");
		// Nos dois (o dia da publicação é dos dois períodos: até as 19h30 é antes, depois disso é depois)
		assertThat(MedidorResultado.promocaoEmUmSoPeriodo(produto("2026-10-10", "2026-10-10"), j)).isNull();
		// Em nenhum
		assertThat(MedidorResultado.promocaoEmUmSoPeriodo(produto("2026-11-01", "2026-11-05"), j)).isNull();
	}

	private static Produto produto(String inicio, String fim) {
		Produto p = new Produto();
		p.setPreco(new BigDecimal("99.90"));
		if (inicio != null) {
			p.setPrecoPromocional(new BigDecimal("79.90"));
			p.setPromocaoInicio(LocalDate.parse(inicio));
			p.setPromocaoFim(LocalDate.parse(fim));
		}
		return p;
	}

}
