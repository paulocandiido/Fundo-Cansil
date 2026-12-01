import { evolucaoCusto, instanteOperacao } from './carteira-dados';
import { Transacao } from '../core/modelos';

describe('Evolução real do custo investido', () => {
  const corretora = { id: 1, codigo: 'TESTE', nome: 'Instituição de teste', ativa: true, legada: false, cnpj: null, verificadoEm: null };
  const compra = (id: number, quantidade: number, valorUnitario: number, moeda = 'BRL'): Transacao => ({
    id, quantidade, valorUnitario, moeda, corretora, simbolo: 'TESTE', tipo: 'COMPRA', dataOperacao: `2026-11-${String(10 + id).padStart(2, '0')}T10:00:00`,
  });

  it('reduz o custo pela média na venda, independentemente do valor recebido', () => {
    const operacoes = [compra(1, 10, 20), compra(2, 10, 30), { ...compra(3, 5, 1000), tipo: 'VENDA' as const }];
    expect(evolucaoCusto(operacoes, 'BRL').map(p => p.valor)).toEqual([200, 500, 375]);
  });

  it('zera o custo ao liquidar a posição e soma outros ativos da mesma moeda', () => {
    const operacoes = [compra(1, 10, 20), { ...compra(2, 2, 50), simbolo: 'OUTRO' }, { ...compra(3, 10, 500), tipo: 'VENDA' as const }];
    expect(evolucaoCusto(operacoes, 'BRL').map(p => p.valor)).toEqual([200, 300, 100]);
    expect(evolucaoCusto(operacoes, 'BRL', 'TESTE').map(p => p.valor)).toEqual([200, 0]);
  });

  it('mantém reais e dólares separados mesmo com símbolos iguais', () => {
    const operacoes = [compra(1, 10, 20), compra(2, 2, 100, 'USD')];
    expect(evolucaoCusto(operacoes, 'BRL').map(p => p.valor)).toEqual([200]);
    expect(evolucaoCusto(operacoes, 'USD').map(p => p.valor)).toEqual([200]);
    expect(evolucaoCusto(operacoes, 'EUR')).toEqual([]);
  });

  it('ordena pelo instante e pelo ID sem alterar a lista original', () => {
    const dataOperacao = '2026-11-18T10:00:00';
    const operacoes = [
      { ...compra(3, 10, 99), tipo: 'VENDA' as const, dataOperacao },
      { ...compra(2, 10, 20), dataOperacao },
      { ...compra(1, 10, 10), dataOperacao },
    ];
    expect(evolucaoCusto(operacoes, 'BRL').map(p => p.valor)).toEqual([100, 300, 150]);
    expect(operacoes.map(o => o.id)).toEqual([3, 2, 1]);
  });

  it('interpreta data sem offset como Brasília e conserva offsets explícitos', () => {
    expect(instanteOperacao('2026-11-18T10:00:00')).toBe(Date.parse('2026-11-18T13:00:00Z'));
    expect(instanteOperacao('2026-11-18T10:00:00-03:00')).toBe(Date.parse('2026-11-18T13:00:00Z'));
    expect(instanteOperacao('2026-11-18T13:00:00+0000')).toBe(Date.parse('2026-11-18T13:00:00Z'));
  });

  it('não gera pontos fictícios em vazio ou valores sem condição de exibição', () => {
    expect(evolucaoCusto([], 'BRL')).toEqual([]);
    expect(evolucaoCusto([{ ...compra(1, 1, 10), dataOperacao: 'data inválida' }, compra(2, 0, 10)], 'BRL')).toEqual([]);
  });
});
