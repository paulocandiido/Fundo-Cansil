import { Component, computed, input } from '@angular/core';
import type { ChartPoint } from './visual';
export type { ChartPoint } from './visual';

@Component({
  selector: 'fc-series-chart',
  template: `
    <div class="series-chart" [class.compact]="compacto()">
      @if (dados().length) {
        <svg viewBox="0 0 760 258" role="img" [attr.aria-label]="descricao()" preserveAspectRatio="xMidYMid meet">
          @for (marca of marcas(); track marca.y) { <line x1="88" x2="740" [attr.y1]="marca.y" [attr.y2]="marca.y" stroke="var(--border,#303036)" stroke-width="1"/><text x="77" [attr.y]="marca.y+4" text-anchor="end">{{ marca.texto }}</text> }
          @for (marca of datas(); track marca.x) { <line [attr.x1]="marca.x" [attr.x2]="marca.x" y1="20" y2="218" stroke="var(--border,#303036)" stroke-width=".7"/><text [attr.x]="marca.x" y="246" text-anchor="middle">{{ marca.texto }}</text> }
          @if (dados().length > 1) { <path [attr.d]="area()" [attr.fill]="cor()" opacity=".08"/><path [attr.d]="linha()" fill="none" [attr.stroke]="cor()" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/> }
          @for (ponto of plot(); track $index) { <circle [attr.cx]="ponto.x" [attr.cy]="ponto.y" [attr.r]="dados().length > 36 ? 1.8 : 3.3" [attr.fill]="cor()"><title>{{ ponto.texto }}</title></circle> }
        </svg>
      } @else { <div class="chart-empty" role="status"><span class="chart-empty-mark" aria-hidden="true">⌁</span><p>{{ vazio() }}</p></div> }
    </div>
  `,
  styles: [`:host{display:block;min-width:0}.series-chart{min-height:200px}svg{width:100%;height:auto;display:block;overflow:visible}text{fill:var(--muted,#a6a6b0);font-family:inherit;font-size:11px;font-variant-numeric:tabular-nums}.chart-empty{min-height:218px;display:grid;place-content:center;text-align:center;gap:6px;padding:28px;color:var(--muted,#a6a6b0);border:1px dashed var(--border,#303036);border-radius:10px;background:repeating-linear-gradient(0deg,transparent,transparent 53px,#ffffff04 54px)}.chart-empty p{max-width:360px;font-size:.85rem;line-height:1.6;margin:0}.chart-empty-mark{font-size:2rem;color:#888894}.compact{min-height:150px}.compact .chart-empty{min-height:165px}@media(max-width:600px){svg{min-width:430px}.series-chart{overflow:auto}.chart-empty{min-width:0}}`],
})
export class SeriesChart {
  readonly pontos = input<readonly ChartPoint[]>([]);
  readonly moeda = input('BRL');
  readonly cor = input('#89b8d9');
  readonly titulo = input('Histórico');
  readonly vazio = input('Os registros aparecerão aqui quando houver dados disponíveis.');
  readonly compacto = input(false);
  readonly dados = computed(() => this.pontos().filter(p => Number.isFinite(p.data) && Number.isFinite(p.valor)).sort((a,b) => a.data-b.data));
  private readonly limites = computed(() => {
    const dados = this.dados(), valores = dados.map(p=>p.valor);
    const menor = Math.min(...valores), maior = Math.max(...valores);
    const margem = Math.max((maior-menor)*.12, Math.abs(maior)*.015, .01);
    const minimo = menor >= 0 ? Math.max(0,menor-margem) : menor-margem;
    return { minimo,maximo:maior+margem,inicio:dados[0]?.data??0,fim:dados.at(-1)?.data??0 };
  });
  readonly plot = computed(() => {
    const l=this.limites();
    return this.dados().map(p=>({x:l.fim===l.inicio?414:88+(p.data-l.inicio)/(l.fim-l.inicio)*652,y:218-(p.valor-l.minimo)/(l.maximo-l.minimo)*198,texto:this.data(p.data)+' · '+this.dinheiro(p.valor)}));
  });
  readonly linha = computed(() => this.plot().map((p,i)=>(i?'L':'M')+p.x.toFixed(2)+' '+p.y.toFixed(2)).join(' '));
  readonly area = computed(() => this.linha()+(this.plot().length?' L'+this.plot().at(-1)!.x.toFixed(2)+' 218 L'+this.plot()[0].x.toFixed(2)+' 218 Z':''));
  readonly marcas = computed(() => {
    const l=this.limites();
    return [0,1,2,3].map(i=>({y:20+i*66,texto:this.dinheiro(l.maximo-(l.maximo-l.minimo)*i/3)}));
  });
  readonly datas = computed(() => {
    const dados=this.dados();if(!dados.length)return [];
    const indices=[...new Set([0,Math.floor((dados.length-1)/2),dados.length-1])];
    return indices.map(i=>({x:this.plot()[i].x,texto:this.data(dados[i].data)}));
  });
  readonly descricao = computed(() => this.titulo()+'. '+this.dados().length+' registros reais.'+(this.dados().length?' Primeiro: '+this.dinheiro(this.dados()[0].valor)+'. Último: '+this.dinheiro(this.dados().at(-1)!.valor)+'.':''));
  private dinheiro(valor:number) { try{return new Intl.NumberFormat('pt-BR',{style:'currency',currency:this.moeda(),maximumFractionDigits:2,notation:Math.abs(valor)>=100000?'compact':'standard'}).format(valor);}catch{return this.moeda()+' '+valor.toFixed(2);} }
  private data(instante:number) {
    const dados=this.dados();
    const mesmoDia=dados.length>1 && dados.at(-1)!.data-dados[0].data<24*60*60*1000;
    return new Intl.DateTimeFormat('pt-BR',mesmoDia?{hour:'2-digit',minute:'2-digit',timeZone:'America/Sao_Paulo'}:{day:'2-digit',month:'short',timeZone:'America/Sao_Paulo'}).format(instante);
  }
}
