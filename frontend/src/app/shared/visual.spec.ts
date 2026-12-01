import { TestBed } from '@angular/core/testing';
import { Consulta } from '../core/modelos';
import { pontosConsultas, instanteConsulta } from './visual';
import { SeriesChart } from './chart';
import { CompositionChart } from './composition';

describe('Visualizações com dados reais', () => {
  const consulta=(id:number,simbolo:string,valor:number,moeda='BRL',consultadoEm='2026-11-18T14:00:00'):Consulta=>({id,simbolo,valor,moeda,consultadoEm,fonte:'BRAPI'});

  it('isola a série pelo ativo e moeda e mantém a ordem das observações sem alterar a origem', () => {
    const origem=[consulta(3,'PETR4',32.1,'BRL','2026-11-18T15:00:00'),consulta(2,'PETR4',200,'USD'),consulta(1,'PETR4',31.5),consulta(4,'VALE3',60)];
    expect(pontosConsultas(origem,'petr4','BRL').map(p=>p.valor)).toEqual([31.5,32.1]);
    expect(origem.map(p=>p.id)).toEqual([3,2,1,4]);
    expect(pontosConsultas(origem,'PETR4','USD').map(p=>p.valor)).toEqual([200]);
  });

  it('interpreta horário sem offset como Brasília e preserva o offset explícito', () => {
    expect(instanteConsulta('2026-11-18T14:00:00')).toBe(Date.parse('2026-11-18T17:00:00Z'));
    expect(instanteConsulta('2026-11-18T17:00:00Z')).toBe(Date.parse('2026-11-18T17:00:00Z'));
    expect(instanteConsulta('2026-11-18T14:00:00-03:00')).toBe(Date.parse('2026-11-18T17:00:00Z'));
  });

  it('descarta observações inválidas e não inventa pontos quando faltam registros', () => {
    expect(pontosConsultas([consulta(1,'PETR4',-1),consulta(2,'PETR4',NaN),consulta(3,'PETR4',30,'BRL','inválida')],'PETR4')).toEqual([]);
    expect(pontosConsultas([],'PETR4')).toEqual([]);
  });

  it('mostra o estado vazio do gráfico sem desenhar série fictícia', () => {
    const fixture=TestBed.createComponent(SeriesChart);fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('svg')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Os registros aparecerão aqui');
  });

  it('uma única consulta aparece como ponto, sem criar uma oscilação', () => {
    const fixture=TestBed.createComponent(SeriesChart);
    fixture.componentRef.setInput('pontos',[{data:Date.parse('2026-11-18T17:00:00Z'),valor:32.1}]);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('circle').length).toBe(1);
    expect(fixture.nativeElement.querySelectorAll('path').length).toBe(0);
    expect(fixture.componentInstance.plot().every(p=>Number.isFinite(p.x)&&Number.isFinite(p.y))).toBe(true);
  });

  it('mantém uma série constante renderizável sem divisão por zero', () => {
    const fixture=TestBed.createComponent(SeriesChart);
    fixture.componentRef.setInput('pontos',[{data:1000,valor:0},{data:2000,valor:0}]);fixture.detectChanges();
    expect(fixture.componentInstance.plot().every(p=>Number.isFinite(p.x)&&Number.isFinite(p.y))).toBe(true);
    expect(fixture.componentInstance.linha()).not.toMatch(/NaN|Infinity/);
  });

  it('o donut usa apenas valores positivos recebidos e percentuais normalizados', () => {
    const fixture=TestBed.createComponent(CompositionChart);
    fixture.componentRef.setInput('itens',[{nome:'PETR4',valor:300,cor:'#c795af'},{nome:'VALE3',valor:100,cor:'#d6b36c'},{nome:'ZERO',valor:0,cor:'#fff'}]);
    fixture.detectChanges();
    expect(fixture.componentInstance.partes().map(p=>p.fracao)).toEqual([.75,.25]);
    expect(fixture.nativeElement.textContent).toContain('75,0%');
    expect(fixture.nativeElement.textContent).not.toContain('ZERO');
  });
});
