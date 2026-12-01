import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { Api, ErroApi } from '../core/api';
import { Consulta, Cotacao, Posicao } from '../core/modelos';
import { Sessao } from '../core/sessao';
import { DataLocalPipe, simboloValido } from '../core/operacao-validadores';
import { AssetBadge, UiIcon } from '../shared/ui';
import { SeriesChart } from '../shared/chart';
import { corAtivo, instanteConsulta, pontosConsultas } from '../shared/visual';
import { consultasRecentes, variacaoEntreConsultas } from './consultas-visuais';

@Component({
  selector: 'app-cotacoes',
  imports: [ReactiveFormsModule, DecimalPipe, RouterLink, DataLocalPipe, AssetBadge, UiIcon, SeriesChart],
  templateUrl: './cotacoes.html',
})
export class CotacoesPage implements OnInit {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly sessao = inject(Sessao);
  private readonly destroyRef = inject(DestroyRef);
  private versao = 0;
  private versaoCotacao = 0;
  private versaoPosicao = 0;
  readonly form = inject(FormBuilder).nonNullable.group({ simbolo: [inject(ActivatedRoute).snapshot.queryParamMap.get('simbolo') ?? '', [Validators.required, simboloValido]] });
  readonly buscando = signal(false);
  readonly carregando = signal(false);
  readonly carregado = signal(false);
  readonly resultado = signal<Cotacao | null>(null);
  readonly historico = signal<Consulta[]>([]);
  readonly erro = signal('');
  readonly erroHistorico = signal('');
  readonly consultaSelecionada = signal<Consulta | null>(null);
  readonly periodo = signal<'todas' | '7d' | '30d'>('todas');
  readonly posicao = signal<Posicao | null>(null);
  readonly posicaoCarregada = signal(false);
  readonly carregandoPosicao = signal(false);
  readonly erroPosicao = signal('');
  readonly recentes = computed(() => consultasRecentes(this.historico()));
  readonly referencia = computed<Cotacao | null>(() => {
    const cotacao = this.resultado();
    if (cotacao) return cotacao;
    const consulta = this.consultaSelecionada();
    return consulta ? { simbolo: consulta.simbolo, preco: consulta.valor, fonte: consulta.fonte, moeda: consulta.moeda ?? 'BRL', nome: null, bolsa: null } : null;
  });
  readonly observacoes = computed(() => {
    const ref = this.referencia();
    return ref ? pontosConsultas(this.historico(), ref.simbolo, ref.moeda ?? 'BRL') : [];
  });
  readonly pontos = computed(() => {
    const dias = this.periodo() === '7d' ? 7 : this.periodo() === '30d' ? 30 : null;
    if (dias === null) return this.observacoes();
    const inicio = Date.now() - dias * 86400000;
    return this.observacoes().filter(p => p.data >= inicio);
  });
  readonly comparacao = computed(() => {
    const ref = this.referencia();
    if (!ref || this.carregando() || this.erroHistorico()) return null;
    return variacaoEntreConsultas(this.historico(), ref.simbolo, ref.moeda ?? 'BRL');
  });
  readonly consultadaEm = computed(() => {
    const ultima = this.observacoes().at(-1);
    if (!ultima) return '';
    return new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short', timeZone: 'America/Sao_Paulo' }).format(ultima.data);
  });
  readonly valorPosicao = computed(() => {
    const posicao = this.posicao(), ref = this.referencia();
    return posicao && ref ? Number(posicao.quantidade) * Number(ref.preco) : null;
  });
  readonly resultadoPosicao = computed(() => {
    const valor = this.valorPosicao(), posicao = this.posicao();
    return valor !== null && posicao ? valor - Number(posicao.custoTotal) : null;
  });

  ngOnInit() { this.carregarHistorico(); }

  buscar() {
    if (this.buscando()) return;
    this.form.controls.simbolo.setValue(this.form.controls.simbolo.value.trim().toUpperCase());
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const simbolo = this.form.controls.simbolo.value, versao = ++this.versaoCotacao;
    this.buscando.set(true); this.erro.set(''); this.resultado.set(null); this.consultaSelecionada.set(null); this.limparPosicao();
    this.api.cotacao(simbolo).pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
      if (versao === this.versaoCotacao) this.buscando.set(false);
    })).subscribe({
      next: cotacao => {
        if (versao !== this.versaoCotacao || this.form.controls.simbolo.value.trim().toUpperCase() !== simbolo) return;
        this.resultado.set(cotacao); this.periodo.set('todas'); this.carregarHistorico(); this.carregarPosicao(cotacao);
      },
      error: (erro: ErroApi) => { if (versao === this.versaoCotacao) this.erro.set(erro.message); this.autenticacao(erro); },
    });
  }

  carregarHistorico() {
    const versao = ++this.versao; this.carregando.set(true); this.erroHistorico.set('');
    this.api.historicoConsultas().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => { if (versao === this.versao) this.carregando.set(false); }))
      .subscribe({ next: lista => {
        if (versao !== this.versao) return;
        this.historico.set([...lista].sort((a, b) => (instanteConsulta(b.consultadoEm) - instanteConsulta(a.consultadoEm) || 0) || b.id - a.id)); this.carregado.set(true);
        if (!this.resultado() && !this.buscando() && !this.erro()) this.consultaSelecionada.set(consultasRecentes(lista)[0] ?? null);
      }, error: (erro: ErroApi) => { if (versao === this.versao) this.erroHistorico.set(erro.message); this.autenticacao(erro); } });
  }

  escolherConsulta(consulta: Consulta) {
    if (this.buscando()) return;
    this.resultado.set(null); this.consultaSelecionada.set(consulta); this.form.controls.simbolo.setValue(consulta.simbolo);
    this.erro.set(''); this.periodo.set('todas'); this.limparPosicao();
    const ref = this.referencia(); if (ref) this.carregarPosicao(ref);
  }

  cor(simbolo: string) { return corAtivo(simbolo); }
  rotuloMoeda(moeda: string) { return moeda === 'BRL' ? 'R$' : moeda === 'USD' ? 'US$' : moeda; }
  miniCurva(consulta: Consulta) {
    const pontos = pontosConsultas(this.historico(), consulta.simbolo, consulta.moeda ?? 'BRL').slice(-20);
    if (pontos.length < 2) return '';
    const minimo = Math.min(...pontos.map(p => p.valor)), maximo = Math.max(...pontos.map(p => p.valor));
    const inicio = pontos[0].data, intervalo = pontos.at(-1)!.data - inicio;
    return pontos.map((p, i) => `${i ? 'L' : 'M'}${(intervalo ? 3 + (p.data - inicio) / intervalo * 94 : 50).toFixed(2)} ${(maximo === minimo ? 14 : 24 - (p.valor - minimo) / (maximo - minimo) * 20).toFixed(2)}`).join(' ');
  }
  variacaoRecente(consulta: Consulta) { return variacaoEntreConsultas(this.historico(), consulta.simbolo, consulta.moeda ?? 'BRL'); }
  selecionada(consulta: Consulta) { const ref = this.referencia(); return ref?.simbolo === consulta.simbolo && (ref.moeda ?? 'BRL') === (consulta.moeda ?? 'BRL'); }

  private limparPosicao() {
    ++this.versaoPosicao; this.posicao.set(null); this.posicaoCarregada.set(false); this.carregandoPosicao.set(false); this.erroPosicao.set('');
  }

  private carregarPosicao(cotacao: Cotacao) {
    const versao = ++this.versaoPosicao, moeda = cotacao.moeda ?? 'BRL';
    this.carregandoPosicao.set(true); this.erroPosicao.set('');
    this.api.carteira().pipe(takeUntilDestroyed(this.destroyRef), finalize(() => {
      if (versao === this.versaoPosicao) this.carregandoPosicao.set(false);
    })).subscribe({
      next: itens => {
        if (versao !== this.versaoPosicao) return;
        this.posicao.set(itens.find(p => p.simbolo === cotacao.simbolo && (p.moeda ?? 'BRL') === moeda) ?? null); this.posicaoCarregada.set(true);
      },
      error: (erro: ErroApi) => { if (versao === this.versaoPosicao) this.erroPosicao.set(erro.message); this.autenticacao(erro); },
    });
  }

  private autenticacao(erro: ErroApi) {
    if (erro.status === 401 && !this.sessao.obterToken()) void this.router.navigate(['/login'], { queryParams: { sessao: 'expirada' } });
  }
}
