import type { Consulta } from '../core/modelos';

export interface ChartPoint { data: number; valor: number }
export interface CompositionItem { nome: string; valor: number; cor: string }

const coresConhecidas: Readonly<Record<string, string>> = {
  PETR4: '#c795af', VALE3: '#d6b36c', ITUB4: '#78a7d5', WEGE3: '#ac99ce', BBDC4: '#72bcb2',
};
const paleta = ['#78a7d5', '#ac99ce', '#d6b36c', '#72bcb2', '#c795af', '#91b68a', '#a0a7d4', '#d09a75'];

export function corAtivo(simbolo: string): string {
  const codigo = simbolo.trim().toUpperCase();
  if (coresConhecidas[codigo]) return coresConhecidas[codigo];
  let hash = 0;
  for (const letra of codigo) hash = (Math.imul(hash, 31) + letra.charCodeAt(0)) >>> 0;
  return paleta[hash % paleta.length];
}

export function iniciais(nome: string): string {
  const partes = nome.trim().split(/\s+/).filter(Boolean);
  return (partes.length > 1 ? partes[0][0] + partes[partes.length - 1][0] : partes[0]?.slice(0, 2) ?? 'FC').toLocaleUpperCase('pt-BR');
}

/** Datas sem offset recebidas pela API representam o horário de Brasília. */
export function instanteConsulta(data: string): number {
  const explicita = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(data);
  return Date.parse(explicita ? data : data + '-03:00');
}

/** Somente observações reais, isoladas por símbolo e moeda; sem interpolar preços. */
export function pontosConsultas(consultas: readonly Consulta[], simbolo: string, moeda = 'BRL'): ChartPoint[] {
  const codigo = simbolo.trim().toUpperCase();
  return consultas
    .filter(item => item.simbolo.toUpperCase() === codigo && (item.moeda ?? 'BRL') === moeda)
    .map(item => ({ data: instanteConsulta(item.consultadoEm), valor: Number(item.valor), id: item.id }))
    .filter(item => Number.isFinite(item.data) && Number.isFinite(item.valor) && item.valor > 0)
    .sort((a, b) => a.data - b.data || a.id - b.id)
    .map(({ data, valor }) => ({ data, valor }));
}
