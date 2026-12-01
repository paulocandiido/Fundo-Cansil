import { Component, DestroyRef, inject, signal } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Sessao } from './core/sessao';
import { registrarNavegacao } from './core/navegacao-assistida';
import { OperacaoEmEnvio } from './core/operacao-em-envio';
import { UiIcon } from './shared/ui';
import { iniciais } from './shared/visual';

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive, UiIcon],
  selector: 'app-root',
  templateUrl: './app.html',
})
export class App {
  readonly sessao = inject(Sessao);
  readonly operacaoEmEnvio = inject(OperacaoEmEnvio);
  private readonly router = inject(Router);
  readonly menuAberto = signal(false);
  readonly rota = signal(this.router.url);
  readonly dataHoje = new Intl.DateTimeFormat('pt-BR',{day:'2-digit',month:'short',year:'numeric',timeZone:'America/Sao_Paulo'}).format(new Date());
  readonly iniciais = iniciais;
  readonly paginas = [
    { rota: '/carteira', nome: 'Minha carteira', icone: 'carteira' },
    { rota: '/operacoes', nome: 'Compras e vendas', icone: 'operacoes' },
    { rota: '/cotacoes', nome: 'Cotações', icone: 'cotacoes' },
    { rota: '/corretoras', nome: 'Corretoras', icone: 'corretoras' },
  ];
  constructor() {
    const cleanup=registrarNavegacao(inject(DOCUMENT) as Parameters<typeof registrarNavegacao>[0],
      () => !!this.sessao.usuario(), () => this.router.navigateByUrl('/carteira'));
    inject(DestroyRef).onDestroy(cleanup);
    this.router.events.pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd),takeUntilDestroyed()).subscribe(event=>{
      this.rota.set(event.urlAfterRedirects);this.menuAberto.set(false);
    });
  }
  titulo() {
    if(this.rota().startsWith('/usuarios'))return 'Usuários';
    return this.paginas.find(p=>this.rota().startsWith(p.rota))?.nome ?? 'Carteira';
  }
  sair() {
    if(this.operacaoEmEnvio.ativa())return;
    this.sessao.limpar();this.menuAberto.set(false);void this.router.navigateByUrl('/login');
  }
}
