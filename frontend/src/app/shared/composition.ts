import { Component, computed, input } from '@angular/core';
import type { CompositionItem } from './visual';
export type { CompositionItem } from './visual';

@Component({
  selector: 'fc-composition',
  template: `
    @if (partes().length) {
      <div class="composition-layout">
        <div class="composition-ring"><svg viewBox="0 0 220 220" role="img" [attr.aria-label]="descricao()"><circle cx="110" cy="110" r="80" fill="none" stroke="var(--border,#303036)" stroke-width="34"/>
          @for (item of partes(); track item.nome) { <circle cx="110" cy="110" r="80" fill="none" [attr.stroke]="item.cor" stroke-width="34" [attr.stroke-dasharray]="item.tamanho+' '+circunferencia" [attr.stroke-dashoffset]="-item.inicio" transform="rotate(-90 110 110)"><title>{{ item.nome }} · {{ porcentagem(item.fracao) }}</title></circle> }
        </svg><span class="composition-center"><strong>{{ totalAtivos() || partes().length }}</strong><small>{{ (totalAtivos() || partes().length) === 1 ? 'ativo' : 'ativos' }}</small></span></div>
        <ul class="composition-legend">@for (item of partes(); track item.nome) { <li><span class="composition-dot" [style.background]="item.cor" aria-hidden="true"></span><span>{{ item.nome }}</span><strong>{{ porcentagem(item.fracao) }}</strong></li> }</ul>
      </div><p class="composition-basis">{{ legenda() }} · {{ moeda() }}</p>
    } @else { <div class="composition-empty"><span class="empty-ring" aria-hidden="true"></span><p>Não há valores investidos para compor o gráfico.</p></div> }
  `,
  styles: [`:host{display:block;min-width:0}.composition-layout{display:flex;align-items:center;justify-content:center;gap:20px;min-height:210px}.composition-ring{position:relative;flex:0 1 200px;min-width:130px;max-width:220px;aspect-ratio:1}svg{display:block;width:100%;height:100%}.composition-center{position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:3px}.composition-center strong{font-size:1.65rem;font-weight:650;line-height:1}.composition-center small{color:var(--muted,#aaa);font-size:.78rem}.composition-legend{list-style:none;padding:0;margin:0;min-width:130px;flex:1;max-width:230px}.composition-legend li{display:flex;align-items:center;gap:9px;margin:13px 0;font-size:.76rem;white-space:nowrap}.composition-legend strong{margin-left:auto;font-variant-numeric:tabular-nums;font-weight:500}.composition-dot{width:9px;height:9px;border-radius:50%;flex:none}.composition-basis{margin:10px 0 0;color:var(--muted,#aaa);font-size:.72rem}.composition-empty{min-height:210px;display:grid;place-content:center;justify-items:center;gap:14px;text-align:center;color:var(--muted,#aaa)}.composition-empty p{font-size:.82rem;line-height:1.5;max-width:240px;margin:0}.empty-ring{width:100px;height:100px;border:17px solid var(--border,#303036);border-radius:50%}@media(max-width:400px){.composition-layout{gap:10px}.composition-legend li{font-size:.7rem;gap:6px}}`],
})
export class CompositionChart {
  readonly itens=input<readonly CompositionItem[]>([]);
  readonly moeda=input('BRL');
  readonly legenda=input('Por valor investido');
  readonly totalAtivos=input(0);
  readonly circunferencia=2*Math.PI*80;
  readonly partes=computed(()=>{
    const itens=this.itens().filter(item=>Number.isFinite(item.valor)&&item.valor>0);
    const total=itens.reduce((s,item)=>s+item.valor,0);let inicio=0;
    return itens.map(item=>{const fracao=item.valor/total;const parte={...item,fracao,inicio,tamanho:fracao*this.circunferencia};inicio+=parte.tamanho;return parte;});
  });
  readonly descricao=computed(()=>this.legenda()+' em '+this.moeda()+'. '+this.partes().map(p=>p.nome+': '+this.porcentagem(p.fracao)).join('; '));
  porcentagem(fracao:number){return new Intl.NumberFormat('pt-BR',{style:'percent',maximumFractionDigits:1,minimumFractionDigits:1}).format(fracao);}
}
