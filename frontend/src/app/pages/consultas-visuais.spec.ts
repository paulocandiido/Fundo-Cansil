import { describe, expect, it } from 'vitest';
import { Consulta } from '../core/modelos';
import { consultasDoAtivo, consultasRecentes, variacaoEntreConsultas } from './consultas-visuais';

const item = (id: number, valor: number, consultadoEm: string, moeda = 'BRL', simbolo = 'PETR4'): Consulta =>
  ({ id, valor, consultadoEm, moeda, simbolo, fonte: 'FONTE' });

describe('Dados visuais das consultas reais', () => {
  it('compara apenas as duas últimas consultas válidas do mesmo ativo e moeda', () => {
    const itens = [item(3, 30, '2026-11-18T12:00:00Z'), item(1, 10, '2026-11-16T12:00:00Z'),
      item(2, 25, '2026-11-17T12:00:00Z'), item(4, 200, '2026-11-19T12:00:00Z', 'USD'),
      item(5, 400, '2026-11-19T13:00:00Z', 'BRL', 'VALE3')];
    expect(variacaoEntreConsultas(itens, 'petr4', 'BRL')).toEqual({ absoluta: 5, percentual: 20 });
    expect(variacaoEntreConsultas(itens, 'PETR4', 'USD')).toBeNull();
  });

  it('não inventa variação com um ponto, preço zero, data inválida ou registros duplicados', () => {
    const observado = item(1, 25, '2026-11-18T12:00:00Z');
    const itens = [observado, observado, item(2, 0, '2026-11-19T12:00:00Z'), item(3, 30, 'inválida')];
    expect(consultasDoAtivo(itens, 'PETR4')).toHaveLength(1);
    expect(variacaoEntreConsultas(itens, 'PETR4')).toBeNull();
  });

  it('mantém a direção negativa e a ordem temporal mesmo com offsets diferentes', () => {
    const itens = [item(2, 18, '2026-11-18T10:00:00-03:00'), item(1, 20, '2026-11-18T12:00:00Z')];
    expect(variacaoEntreConsultas(itens, 'PETR4')).toEqual({ absoluta: -2, percentual: -10 });
  });

  it('agrupa os cards por ativo e moeda, com a última observação de cada grupo', () => {
    const itens = [item(1, 25, '2026-11-16T12:00:00Z'), item(2, 27, '2026-11-18T12:00:00Z'),
      item(3, 8, '2026-11-17T12:00:00Z', 'USD'), item(4, 30, '2026-11-18T14:00:00Z', 'BRL', 'VALE3')];
    expect(consultasRecentes(itens).map(c => c.id)).toEqual([4, 2, 3]);
    expect(itens.map(c => c.id)).toEqual([1, 2, 3, 4]);
  });
});
