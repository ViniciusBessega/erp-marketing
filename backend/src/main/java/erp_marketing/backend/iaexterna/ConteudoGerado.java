package erp_marketing.backend.iaexterna;

/**
 * O que a IA externa devolveu: a legenda e, se foi pedida, a imagem (já com o logo e a etiqueta de oferta compostos
 * pela IA).
 *
 * @param imagem nula quando o pedido não tinha foto do produto (RN11)
 */
public record ConteudoGerado(String legenda, byte[] imagem, String imagemMime) {
}
