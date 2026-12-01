import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { Api, ErroApi } from '../core/api';
import { ConsultaCnpj, Corretora, PosicaoCorretora } from '../core/modelos';
import { cnpjValido, normalizarCnpj } from '../core/cnpj';
import { Sessao } from '../core/sessao';
import { OperacaoEmEnvio } from '../core/operacao-em-envio';
import { UiIcon } from '../shared/ui';
import { iniciais } from '../shared/visual';

@Component({
  selector: 'app-corretoras',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, DecimalPipe, UiIcon],
  templateUrl: './corretoras.html',
})
export class CorretorasPage implements OnInit {
  private readonly api = inject(Api);
  private readonly destroyRef = inject(DestroyRef);
  private readonly router = inject(Router);
  private readonly sessao = inject(Sessao);
  private versaoConsulta = 0;
  private loginPendente = false;
  private versaoParticipacao = 0;
  readonly enviando = inject(OperacaoEmEnvio).ativa;
  readonly carregando = signal(false);
  readonly consultando = signal(false);
  readonly erro = signal('');
  readonly erroLista = signal('');
  readonly sucesso = signal('');
  readonly incerto = signal(false);
  readonly carregada = signal(false);
  readonly corretoras = signal<Corretora[]>([]);
  readonly posicoes = signal<PosicaoCorretora[]>([]);
  readonly carregandoParticipacao = signal(false);
  readonly participacaoCarregada = signal(false);
  readonly erroParticipacao = signal('');
  readonly iniciais = iniciais;
  readonly totaisInvestidos = computed(() => {
    const ids = new Set(this.corretoras().map(c => c.id));
    const totais = new Map<string, number>();
    for (const p of this.posicoes()) {
      const valor = Number(p.custoTotal);
      if (!ids.has(p.corretora.id) || !(Number(p.quantidade) > 0) || !Number.isFinite(valor) || valor < 0) continue;
      const moeda = p.moeda || 'BRL';
      totais.set(moeda, (totais.get(moeda) ?? 0) + valor);
    }
    return [...totais].sort(([a], [b]) => a.localeCompare(b)).map(([moeda, valor]) => ({ moeda, valor }));
  });
  readonly corretorasAtivas = computed(() => this.corretoras().filter(c => c.ativa && !c.legada && !c.removida).length);
  readonly consulta = signal<ConsultaCnpj | null>(null);
  readonly legada = signal<Corretora | null>(null);
  readonly removendo = signal<Corretora | null>(null);
  readonly form = inject(FormBuilder).nonNullable.group({
    cnpj: ['', [Validators.required, c => cnpjValido(c.value) ? null : { cnpj: true }]],
  });
  constructor() {
    this.form.controls.cnpj.valueChanges.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      ++this.versaoConsulta; this.consulta.set(null); this.consultando.set(false); this.erro.set(''); this.sucesso.set('');
    });
  }
  ngOnInit() { this.carregar(); }
  carregar() {
    if (this.carregando() || this.enviando()) return;
    this.carregando.set(true); this.erroLista.set('');
    this.api.corretoras().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.carregando.set(false))).subscribe({
      next: lista => {
        this.corretoras.set(lista); this.carregada.set(true); this.incerto.set(false); this.removendo.set(null);
        this.carregarParticipacao();
      },
      error: (e: ErroApi) => { this.erroLista.set(e.message); this.autenticacao(e); },
    });
  }
  carregarParticipacao() {
    const versao = ++this.versaoParticipacao;
    this.erroParticipacao.set('');
    if (!this.corretoras().length) {
      this.posicoes.set([]); this.participacaoCarregada.set(true); this.carregandoParticipacao.set(false);
      return;
    }
    this.carregandoParticipacao.set(true);
    this.api.carteiraPorCorretora().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
      if (versao === this.versaoParticipacao) this.carregandoParticipacao.set(false);
    })).subscribe({
      next: lista => {
        if (versao !== this.versaoParticipacao) return;
        const ids = new Set(this.corretoras().map(c => c.id));
        this.posicoes.set(lista.filter(p => ids.has(p.corretora.id))); this.participacaoCarregada.set(true);
      },
      error: (e: ErroApi) => {
        if (versao !== this.versaoParticipacao) return;
        this.erroParticipacao.set('Não foi possível atualizar os valores investidos.'); this.autenticacao(e);
      },
    });
  }
  valoresCorretora(id: number) {
    const grupos = new Map<string, { valor: number; ativos: Set<string> }>();
    for (const p of this.posicoes()) {
      const valor = Number(p.custoTotal);
      if (p.corretora.id !== id || !(Number(p.quantidade) > 0) || !Number.isFinite(valor) || valor < 0) continue;
      const moeda = p.moeda || 'BRL';
      const grupo = grupos.get(moeda) ?? { valor: 0, ativos: new Set<string>() };
      grupo.valor += valor; grupo.ativos.add(p.simbolo); grupos.set(moeda, grupo);
    }
    return [...grupos].sort(([a], [b]) => a.localeCompare(b)).map(([moeda, grupo]) => {
      const total = this.totaisInvestidos().find(t => t.moeda === moeda)?.valor ?? 0;
      return { moeda, valor: grupo.valor, ativos: grupo.ativos.size, percentual: total > 0 ? Math.min(100, grupo.valor / total * 100) : 0 };
    });
  }
  corCorretora(id: number) { return ['#78a7d5', '#ac99ce', '#72bcb2', '#d6b36c'][Math.abs(id - 1) % 4]; }
  consultar() {
    this.form.controls.cnpj.markAsTouched();
    if (this.form.controls.cnpj.invalid || this.enviando() || this.consultando()) return;
    const versao = ++this.versaoConsulta;
    const cnpj = normalizarCnpj(this.form.controls.cnpj.value);
    this.consultando.set(true); this.consulta.set(null); this.erro.set('');
    this.api.consultarCnpj(cnpj).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
      if (versao === this.versaoConsulta) this.consultando.set(false);
    })).subscribe({
      next: dados => {
        if (versao !== this.versaoConsulta) return;
        if (dados.cnpj !== cnpj || !dados.razaoSocial?.trim()) { this.erro.set('A consulta não confirmou o CNPJ informado. Tente novamente.'); return; }
        this.consulta.set(dados);
      },
      error: (e: ErroApi) => { if (versao === this.versaoConsulta) this.erro.set(e.message); this.autenticacao(e); },
    });
  }
  regularizar(corretora: Corretora) {
    if (this.enviando() || this.incerto() || !corretora.legada) return;
    this.legada.set(corretora);
    this.form.reset({ cnpj: '' });
  }
  cancelarRegularizacao() {
    if (this.enviando() || this.incerto()) return;
    this.legada.set(null); this.form.enable(); this.form.reset({ cnpj: '' });
  }
  salvar() {
    this.form.markAllAsTouched();
    const empresa = this.consulta(), dados = this.form.getRawValue();
    if (this.form.invalid || !empresa || empresa.cnpj !== normalizarCnpj(dados.cnpj)
        || this.enviando() || this.incerto() || this.carregando() || !this.carregada()) return;
    this.enviando.set(true); this.form.disable({ emitEvent: false }); this.erro.set(''); this.sucesso.set('');
    this.api.cadastrarCorretora({ cnpj: empresa.cnpj,
      ...(this.legada() ? { corretoraLegadaId: this.legada()!.id } : {}) }).pipe(
        takeUntilDestroyed(this.destroyRef), finalize(() => {
          this.enviando.set(false); this.form.enable({ emitEvent: false });
          this.encaminharAoLogin();
        }),
      ).subscribe({
      next: corretora => {
        this.corretoras.update(lista => [...lista.filter(c => c.id !== corretora.id), corretora].sort((a,b) => a.nome.localeCompare(b.nome)));
        this.legada.set(null); this.form.reset({ cnpj: '' });
        this.sucesso.set('Corretora cadastrada: ' + corretora.nome + '.');
      },
      error: (e: ErroApi) => { this.erro.set(e.message); this.incerto.set(e.resultadoIncerto); this.autenticacao(e); },
    });
  }
  solicitarRemocao(corretora: Corretora) {
    if (this.enviando() || this.carregando() || this.incerto()) return;
    this.removendo.set(corretora); this.erro.set(''); this.sucesso.set('');
  }
  cancelarRemocao() { if (!this.enviando()) this.removendo.set(null); }
  confirmarRemocao() {
    const corretora = this.removendo();
    if (!corretora || this.enviando() || this.incerto() || this.carregando()) return;
    this.enviando.set(true); this.form.disable({ emitEvent: false });
    this.api.removerCorretora(corretora.id).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
      this.enviando.set(false); this.form.enable({ emitEvent: false }); this.encaminharAoLogin();
    })).subscribe({
      next: () => {
        this.corretoras.update(lista => lista.filter(c => c.id !== corretora.id));
        this.posicoes.update(lista => lista.filter(p => p.corretora.id !== corretora.id));
        if (this.legada()?.id === corretora.id) { this.legada.set(null); this.form.reset({ cnpj: '' }); }
        this.removendo.set(null);
        this.sucesso.set('Corretora e operações relacionadas excluídas.');
      },
      error: (e: ErroApi) => { this.erro.set(e.message); this.incerto.set(e.resultadoIncerto); this.autenticacao(e); },
    });
  }
  private autenticacao(e: ErroApi) {
    if (e.status === 401 && !this.sessao.obterToken()) {
      this.loginPendente = true;
      this.encaminharAoLogin();
    }
  }
  private encaminharAoLogin() {
    if (!this.loginPendente || this.enviando() || this.destroyRef.destroyed) return;
    this.loginPendente = false;
    void this.router.navigate(['/login'], { queryParams: { sessao: 'expirada' } });
  }
}
