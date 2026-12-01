import { Transacao } from '../core/modelos';

export interface PontoCusto { data: number; valor: number }

/** O servidor registra dataOperacao no horário de Brasília, sem offset. */
export function instanteOperacao(data: string): number {
  return Date.parse(/[zZ]$|[+-]\d{2}:?\d{2}$/.test(data) ? data : data + '-03:00');
}

/** Custo remanescente por operação; preço de venda não é custo ou rentabilidade. */
export function evolucaoCusto(transacoes: readonly Transacao[], moeda: string, simbolo?: string): PontoCusto[] {
  const estados = new Map<string, { quantidade: number; custo: number }>();
  const pontos: PontoCusto[] = [];
  const ordenadas = transacoes
    .filter(t => (t.moeda ?? 'BRL') === moeda && (!simbolo || t.simbolo === simbolo))
    .map(operacao => ({ operacao, data: instanteOperacao(operacao.dataOperacao) }))
    .filter(item => Number.isFinite(item.data))
    .sort((a, b) => a.data - b.data || a.operacao.id - b.operacao.id);

  for (const { operacao, data } of ordenadas) {
    const quantidade = Number(operacao.quantidade);
    const preco = Number(operacao.valorUnitario);
    if (!(quantidade > 0) || !(preco > 0) || !Number.isFinite(quantidade) || !Number.isFinite(preco)) continue;
    const estado = estados.get(operacao.simbolo) ?? { quantidade: 0, custo: 0 };
    if (operacao.tipo === 'COMPRA') {
      estado.quantidade += quantidade;
      estado.custo += quantidade * preco;
    } else {
      const media = estado.quantidade > 0 ? estado.custo / estado.quantidade : 0;
      estado.quantidade = Math.max(0, estado.quantidade - quantidade);
      estado.custo = estado.quantidade > 0 ? estado.quantidade * media : 0;
    }
    estados.set(operacao.simbolo, estado);
    pontos.push({ data, valor: [...estados.values()].reduce((total, item) => total + item.custo, 0) });
  }
  return pontos;
}
