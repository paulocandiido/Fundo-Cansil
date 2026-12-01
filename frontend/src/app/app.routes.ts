import { Routes } from '@angular/router';
import { administrador, autenticado, visitante } from './core/auth.guard';
import type { UsuariosPage } from './pages/usuarios';
import type { OperacoesPage } from './pages/operacoes';
import type { CorretorasPage } from './pages/corretoras';

export const routes: Routes = [
  { path: 'usuarios', loadComponent: () => import('./pages/usuarios').then(m => m.UsuariosPage), canActivate: [administrador], canDeactivate: [(page: UsuariosPage) => !page.enviando()], title: 'Usuários | Fundo Cansil' },
  { path: 'corretoras', loadComponent: () => import('./pages/corretoras').then(m => m.CorretorasPage), canActivate: [autenticado], canDeactivate: [(page: CorretorasPage) => !page.enviando()], title: 'Minhas corretoras | Fundo Cansil' },
  { path: 'login', loadComponent: () => import('./pages/login').then(m => m.LoginPage), canActivate: [visitante], title: 'Entrar | Fundo Cansil' },
  { path: 'cadastro', loadComponent: () => import('./pages/cadastro').then(m => m.CadastroPage), canActivate: [visitante], title: 'Criar conta | Fundo Cansil' },
  { path: 'carteira', loadComponent: () => import('./pages/carteira').then(m => m.CarteiraPage), canActivate: [autenticado], title: 'Minha carteira | Fundo Cansil' },
  { path: 'operacoes', loadComponent: () => import('./pages/operacoes').then(m => m.OperacoesPage), canActivate: [autenticado], canDeactivate: [(page: OperacoesPage) => !page.enviando()], title: 'Compras e vendas | Fundo Cansil' },
  { path: 'cotacoes', loadComponent: () => import('./pages/cotacoes').then(m => m.CotacoesPage), canActivate: [autenticado], title: 'Cotações | Fundo Cansil' },
  { path: '', pathMatch: 'full', redirectTo: 'carteira' },
  { path: '**', redirectTo: 'login' },
];
