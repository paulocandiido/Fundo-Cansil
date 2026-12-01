import { Consulta } from '../core/modelos';
import { instanteConsulta } from '../shared/visual';

/** Observações da conta, sem confundi-las com uma série histórica da bolsa. */
export function consultasDoAtivo(consultas: readonly Consulta[], simbolo: string, moeda = 'BRL'): Consulta[] {
  const codigo = simbolo.trim().toUpperCase();
  const unicas = new Map<number, Consulta>();
  for (const consulta of consultas) {
    if (consulta.simbolo.trim().toUpperCase() !== codigo || (consulta.moeda ?? 'BRL') !== moeda
      || !Number.isFinite(Number(consulta.valor)) || Number(consulta.valor) <= 0
      || !Number.isFinite(instanteConsulta(consulta.consultadoEm))) continue;
    unicas.set(consulta.id, consulta);
  }
  return [...unicas.values()].sort((a, b) => instanteConsulta(a.consultadoEm) - instanteConsulta(b.consultadoEm) || a.id - b.id);
}

export function variacaoEntreConsultas(consultas: readonly Consulta[], simbolo: string, moeda = 'BRL') {
  const itens = consultasDoAtivo(consultas, simbolo, moeda);
  if (itens.length < 2) return null;
  const anterior = Number(itens[itens.length - 2].valor), atual = Number(itens[itens.length - 1].valor);
  return { absoluta: atual - anterior, percentual: ((atual - anterior) / anterior) * 100 };
}

export function consultasRecentes(consultas: readonly Consulta[], limite = 3): Consulta[] {
  const ordenadas = [...consultas].filter(c => Number.isFinite(instanteConsulta(c.consultadoEm))
    && Number.isFinite(Number(c.valor)) && Number(c.valor) > 0)
    .sort((a, b) => instanteConsulta(b.consultadoEm) - instanteConsulta(a.consultadoEm) || b.id - a.id);
  const ativos = new Map<string, Consulta>();
  for (const consulta of ordenadas) {
    const chave = `${consulta.simbolo.trim().toUpperCase()}:${consulta.moeda ?? 'BRL'}`;
    if (!ativos.has(chave)) ativos.set(chave, consulta);
    if (ativos.size >= limite) break;
  }
  return [...ativos.values()];
}
