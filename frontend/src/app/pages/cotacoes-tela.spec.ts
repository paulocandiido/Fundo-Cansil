import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { CotacoesPage } from './cotacoes';
import { Sessao } from '../core/sessao';

describe('Tela de cotações', () => {
  const base = 'http://localhost:8080/api';
  const historico = base + '/cotacoes/historico';
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    TestBed.inject(Sessao).definirToken('token-de-teste');
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  function abrir() {
    const fixture = TestBed.createComponent(CotacoesPage);
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;
    function clicar(seletor: string) {
      tela.querySelector<HTMLButtonElement>(seletor)!.click();
      fixture.detectChanges();
    }
    return { fixture, tela, clicar };
  }

  function consulta(id: number, simbolo: string, valor: number, dias: number, moeda?: string) {
    const consultadoEm = new Date(Date.now() - dias * 86400000).toISOString();
    return { id, simbolo, valor, fonte: 'Histórico', consultadoEm, moeda };
  }

  it('compara consultas, filtra períodos e exibe a posição do ativo na moeda selecionada', () => {
    const { fixture, tela, clicar } = abrir();
    const lista = [consulta(1, 'PETR4', 20, 15), consulta(2, 'AAPL', 130, 2, 'USD'),
      consulta(3, 'PETR4', 30, 1), consulta(4, 'AAPL', 100, 0, 'USD')];
    http.expectOne(historico).flush(lista);
    fixture.detectChanges();
    expect(tela.querySelector('#titulo-analise-cotacao')?.textContent).toBe('AAPL');
    expect(tela.querySelector('.quote-comparison .negative')).toBeTruthy();
    clicar('.recent-quote:nth-child(2)');
    expect(tela.querySelector('.quote-position')?.textContent).toContain('Consultando');
    http.expectOne(base + '/carteira').flush([
      { simbolo: 'PETR4', moeda: 'USD', quantidade: 8, precoMedio: 10, custoTotal: 80 },
      { simbolo: 'PETR4', quantidade: 2, precoMedio: 20, custoTotal: 40 }
    ]);
    fixture.detectChanges();
    expect(tela.querySelector('.position-quantity')?.textContent).toContain('2 cotas');
    expect(tela.querySelector('.quote-position dd.positive')?.textContent).toContain('20');
    expect(tela.querySelector('.quote-comparison .positive')).toBeTruthy();
    expect(tela.querySelectorAll('.recent-sparkline')).toHaveLength(2);
    clicar('.quote-periods button:nth-child(2)');
    expect(tela.querySelector('.single-observation')).toBeTruthy();
    clicar('.quote-periods button:nth-child(3)');
    expect(tela.querySelector('.single-observation')).toBeNull();
    clicar('.quote-periods button:first-child');
    expect(tela.querySelector('.quote-periods button')?.getAttribute('aria-pressed')).toBe('true');
  });

  it('permite atualizar após falha no histórico e preserva a lista se a atualização falhar', () => {
    const { fixture, tela, clicar } = abrir();
    const falha = { status: 503, statusText: 'Unavailable' };
    http.expectOne(historico).flush({}, falha);
    fixture.detectChanges();
    expect(tela.textContent).toContain('Histórico indisponível');
    clicar('.quote-consultations button');
    http.expectOne(historico).flush([consulta(1, 'VALE3', 52, 1)]);
    fixture.detectChanges();
    clicar('.recent-quote');
    http.expectOne(base + '/carteira').flush({}, falha);
    fixture.detectChanges();
    expect(tela.querySelector('.quote-position [role=alert]')).toBeTruthy();
    clicar('.quote-consultations button');
    http.expectOne(historico).flush({}, falha);
    fixture.detectChanges();
    expect(tela.querySelector('.quote-consultations [role=alert]')?.textContent).toContain('desatualizados');
    expect(tela.querySelector('tbody')?.textContent).toContain('VALE3');
  });

  it('valida o símbolo e mostra a cotação consultada mesmo sem posição na carteira', () => {
    const { fixture, tela, clicar } = abrir();
    http.expectOne(historico).flush([]);
    fixture.detectChanges();
    clicar('.quote-search button');
    expect(tela.querySelector('.field-error')?.textContent).toContain('código válido');
    const campo = tela.querySelector<HTMLInputElement>('#simbolo-busca')!;
    campo.value = 'aapl';
    campo.dispatchEvent(new Event('input'));
    clicar('.quote-search button');
    expect(campo.readOnly).toBe(true);
    http.expectOne(base + '/cotacoes/AAPL').flush({ simbolo: 'AAPL', moeda: 'USD', nome: 'Apple', bolsa: 'NASDAQ', preco: 125, fonte: 'Teste' });
    http.expectOne(historico).flush([]);
    http.expectOne(base + '/carteira').flush([]);
    fixture.detectChanges();
    expect(tela.querySelector('.quote-current-price')?.textContent).toContain('US$');
    expect(tela.querySelector('.quote-position')?.textContent).toContain('não possui uma posição');
    expect(tela.querySelector('.asset-facts a')?.getAttribute('href')).toContain('mercado=USA');
  });
});
