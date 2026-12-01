import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { App } from './app';
import { routes } from './app.routes';
import { Api } from './core/api';
import { OperacaoEmEnvio } from './core/operacao-em-envio';
import { Sessao } from './core/sessao';

describe('Navegação pelas rotas do aplicativo', () => {
  let fixture: ComponentFixture<App>;
  let tela: HTMLElement;
  let router: Router;
  let sessao: Sessao;

  beforeEach(() => {
    const listaVazia = () => of([]);
    TestBed.configureTestingModule({ providers: [
      provideRouter(routes),
      { provide: Api, useValue: {
        carteira: listaVazia, transacoes: listaVazia, corretoras: listaVazia,
        carteiraPorCorretora: listaVazia, historicoConsultas: listaVazia, usuarios: listaVazia,
      } },
    ] });
    router = TestBed.inject(Router);
    sessao = TestBed.inject(Sessao);
    fixture = TestBed.createComponent(App);
    tela = fixture.nativeElement;
    fixture.detectChanges();
  });

  async function abrir(url: string) {
    await router.navigateByUrl(url);
    fixture.detectChanges();
    await fixture.whenStable();
  }

  function entrar() {
    sessao.definirToken('token-de-teste');
    sessao.identificar({ id: 1, nome: 'Ana Silva', email: 'ana@teste.invalid', papel: 'ADMIN' });
    fixture.detectChanges();
  }

  it('redireciona o visitante ao login e permite acessar o cadastro', async () => {
    await abrir('/usuarios');
    expect(router.url).toBe('/login');
    expect(tela.querySelector('.auth-card h2')?.textContent).toBe('Entre na sua conta');
    tela.querySelector<HTMLAnchorElement>('.auth-switch a')!.click();
    await fixture.whenStable();
    expect(router.url).toBe('/cadastro');
    expect(tela.querySelector('.auth-card h2')?.textContent).toBe('Criar sua conta');
  });

  it('abre cada página pelo menu do administrador e atualiza o título e o link ativo', async () => {
    entrar();
    await abrir('/');
    expect(router.url).toBe('/carteira');
    expect(tela.querySelector('main h1')?.textContent).toBe('Minha carteira');
    for (const [rota, titulo, cabecalho] of [
      ['/usuarios', 'Usuários', 'Usuários'],
      ['/corretoras', 'Corretoras', 'Minhas corretoras'],
      ['/operacoes', 'Compras e vendas', 'Compras e vendas'],
      ['/cotacoes', 'Cotações', 'Cotações'],
    ]) {
      tela.querySelector<HTMLButtonElement>('.menu-toggle')!.click();
      fixture.detectChanges();
      const link = tela.querySelector<HTMLAnchorElement>(`nav a[href="${rota}"]`)!;
      link.click();
      await fixture.whenStable();
      expect(tela.querySelector('main h1')?.textContent).toBe(cabecalho);
      expect(tela.querySelector('.breadcrumb strong')?.textContent).toBe(titulo);
      expect(link.getAttribute('aria-current')).toBe('page');
      expect(tela.querySelector('.menu-toggle')?.getAttribute('aria-expanded')).toBe('false');
    }
  });

  it('fecha o menu pelo fundo ou por Escape e só permite sair após concluir o envio', async () => {
    entrar();
    await abrir('/carteira');
    const menu = tela.querySelector<HTMLButtonElement>('.menu-toggle')!;
    menu.click();
    fixture.detectChanges();
    tela.querySelector<HTMLButtonElement>('.nav-scrim')!.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('false');
    menu.click();
    fixture.detectChanges();
    menu.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();
    expect(tela.querySelector('.nav-scrim')).toBeNull();

    const envio = TestBed.inject(OperacaoEmEnvio);
    const sair = tela.querySelector<HTMLButtonElement>('.signout')!;
    envio.ativa.set(true);
    fixture.detectChanges();
    expect(sair.disabled).toBe(true);
    sair.click();
    expect(sessao.obterToken()).toBe('token-de-teste');
    envio.ativa.set(false);
    fixture.detectChanges();
    sair.click();
    await fixture.whenStable();
    expect(router.url).toBe('/login');
    expect(sessao.obterToken()).toBeNull();
    expect(tela.querySelector('.sidebar')).toBeNull();
  });
});
