import { Component, computed, input } from '@angular/core';
import { corAtivo } from './visual';

const icons: Readonly<Record<string, string>> = {
  carteira: 'M3 8h18v12H3z M3 8V5h14v3 M16 13h5v4h-5z',
  wallet: 'M3 8h18v12H3z M3 8V5h14v3 M16 13h5v4h-5z',
  operacoes: 'M4 7h15m-4-4 4 4-4 4 M20 17H5m4-4-4 4 4 4',
  swap: 'M4 7h15m-4-4 4 4-4 4 M20 17H5m4-4-4 4 4 4',
  cotacoes: 'm3 16 5-6 5 4 8-10 M17 4h4v4',
  chart: 'm3 16 5-6 5 4 8-10 M17 4h4v4',
  corretoras: 'm12 3 10 5-10 5L2 8z M3 12l9 5 9-5 M3 16l9 5 9-5',
  layers: 'm12 3 10 5-10 5L2 8z M3 12l9 5 9-5 M3 16l9 5 9-5',
  usuarios: 'M16 21v-3a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v3 M9 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M22 21v-3a4 4 0 0 0-3-3.87 M16 2a4 4 0 0 1 0 8',
  users: 'M16 21v-3a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v3 M9 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M22 21v-3a4 4 0 0 0-3-3.87 M16 2a4 4 0 0 1 0 8',
  sair: 'M9 4H4v16h5 M13 7l5 5-5 5 M7 12h11',
  logout: 'M9 4H4v16h5 M13 7l5 5-5 5 M7 12h11',
  refresh: 'M20 7v5h-5 M20 12a8 8 0 1 0-2 6',
  search: 'M10 3a7 7 0 1 0 0 14 7 7 0 0 0 0-14 M15 15l6 6',
  plus: 'M12 5v14 M5 12h14',
  arrow: 'M5 12h14 M14 7l5 5-5 5',
  'arrow-right': 'M5 12h14 M14 7l5 5-5 5',
  'arrow-up-right': 'M6 18 18 6 M6 6h12v12',
  chevron: 'm9 5 7 7-7 7',
  down: 'm6 9 6 6 6-6',
  close: 'm6 6 12 12 M18 6 6 18',
  check: 'm5 12 4 4L19 6',
  shield: 'm12 2 8 4v6c0 5-8 10-8 10S4 17 4 12V6z m-4 10 3 3 5-6',
  lock: 'M6 10h12v11H6z M8 10V6a4 4 0 0 1 8 0v4 M12 14v3',
  trash: 'M3 6h18 M6 6l1 15h10l1-15 M9 6V3h6v3 M10 10v7 M14 10v7',
  edit: 'm15 4 5 5 M4 20l4-1L21 6l-5-5L3 14z',
  eye: 'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12 M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6',
  'eye-off': 'M3 3l18 18 M10 5c7-2 12 7 12 7a23 23 0 0 1-4 4 M6 6a25 25 0 0 0-4 6s4 7 10 7a13 13 0 0 0 5-1 M10 10a3 3 0 0 0 4 4',
  building: 'M4 21V7l8-4 8 4v14 M2 21h20 M8 9v2 M12 9v2 M16 9v2 M8 14v2 M12 14v2 M16 14v2 M10 21v-3h4v3',
  menu: 'M4 6h16 M4 12h16 M4 18h16',
  history: 'M3 3v6h6 M3 9a9 9 0 1 1 1 9 M12 7v5l3 2',
  info: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20 M12 11v6 M12 7h.01',
  trend: 'm3 17 6-6 4 4 8-10 M15 5h6v6',
};

@Component({
  selector: 'fc-icon',
  template: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path [attr.d]="caminho()" /></svg>',
  styles: [':host{display:inline-flex;width:1.25em;height:1.25em;flex:none;align-items:center;justify-content:center;vertical-align:middle}svg{display:block;width:100%;height:100%;overflow:visible}'],
})
export class UiIcon {
  readonly name = input('chart');
  readonly caminho = computed(() => icons[this.name()] ?? icons['chart']);
}

@Component({
  selector: 'fc-asset',
  template: '<span class="asset-avatar" [style.--asset-color]="cor()" aria-hidden="true">{{ letra() }}</span>',
  styles: [':host{display:inline-flex;flex:none}.asset-avatar{display:grid;place-items:center;width:36px;height:36px;border-radius:50%;color:#fff;background:color-mix(in srgb,var(--asset-color) 72%,#202024);border:1px solid color-mix(in srgb,var(--asset-color) 65%,transparent);font-size:.9rem;font-weight:750;line-height:1}'],
})
export class AssetBadge {
  readonly simbolo = input('');
  readonly cor = computed(() => corAtivo(this.simbolo()));
  readonly letra = computed(() => this.simbolo().trim().slice(0,1).toUpperCase() || '·');
}

@Component({
  selector: 'fc-auth-artwork',
  template: `
    <svg class="auth-art" viewBox="0 0 680 270" fill="none" aria-hidden="true" focusable="false">
      <defs><linearGradient id="auth-curve-area" x1="0" y1="0" x2="0" y2="1"><stop stop-color="#82c793" stop-opacity=".2"/><stop offset="1" stop-color="#82c793" stop-opacity="0"/></linearGradient></defs>
      <path d="M20 30H660M20 85H660M20 140H660M20 195H660M20 250H660M20 30V250M148 30V250M276 30V250M404 30V250M532 30V250M660 30V250" stroke="#29292e" stroke-width="1"/>
      <path d="M20 212 42 195 62 202 88 163 110 172 130 132 150 145 173 108 190 124 212 91 232 117 252 111 274 143 296 163 316 155 338 184 360 169 380 147 402 155 422 121 443 130 465 103 486 122 508 91 529 103 550 71 571 85 592 56 615 66 638 36 660 45V250H20Z" fill="url(#auth-curve-area)"/>
      <path d="M20 212 42 195 62 202 88 163 110 172 130 132 150 145 173 108 190 124 212 91 232 117 252 111 274 143 296 163 316 155 338 184 360 169 380 147 402 155 422 121 443 130 465 103 486 122 508 91 529 103 550 71 571 85 592 56 615 66 638 36 660 45" stroke="#82c793" stroke-width="2.5" stroke-linejoin="round"/>
      <path d="M20 242 52 228 84 232 116 206 148 213 180 188 212 198 244 189 276 217 308 222 340 227 372 211 404 216 436 197 468 204 500 184 532 188 564 159 596 166 628 150 660 157" stroke="#89b8d9" stroke-width="2" stroke-linejoin="round"/>
      <g stroke="#82c793" fill="#82c793"><path d="M73 174v40M122 148v45M173 111v41M222 112v34M413 145v41M462 134v44M560 94v45M610 74v40"/><path d="M69 183h8v19h-8zM118 158h8v24h-8zM169 122h8v18h-8zM218 117h8v21h-8zM409 152h8v24h-8zM458 142h8v26h-8zM556 106h8v19h-8zM606 84h8v20h-8z"/></g>
      <g stroke="#e09599" fill="#e09599"><path d="M248 127v47M274 143v38M299 162v47M325 181v43M488 126v42M585 101v41"/><path d="M244 136h8v26h-8zM270 153h8v20h-8zM295 173h8v25h-8zM321 189h8v25h-8zM484 136h8v23h-8zM581 111h8v20h-8z"/></g>
      <circle cx="212" cy="91" r="4" fill="#82c793"/><circle cx="660" cy="45" r="4" fill="#82c793"/>
    </svg>
  `,
  styles: [':host{display:block;width:100%;pointer-events:none}.auth-art{display:block;width:100%;height:auto;overflow:visible}'],
})
export class AuthArtwork {}
