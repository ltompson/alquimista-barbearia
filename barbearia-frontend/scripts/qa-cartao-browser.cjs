'use strict';
// Executa o Angular real compilado, apenas com API simulada e dados de QA.
const { chromium } = require('playwright');
const { createServer } = require('node:http');
const { readFile, mkdir } = require('node:fs/promises');
const { resolve, extname, sep } = require('node:path');
const assert = require('node:assert/strict');
const root = resolve('dist/barbearia-frontend/browser');
const token='a'.repeat(43);
const data={carimbos:6,totalRealizados:6,recompensasDisponiveis:0,faltam:4,ultimosServicos:[
  {nome:'Corte social ou degradê',data:'2026-12-20',gratuito:false},
  {nome:'Barba completa',data:'2026-12-12',gratuito:false}
]};
const ficha={id:810,cliente:{nome:'Cliente QA Imagem',telefone:'86999990000'},barbeiro:{id:27,nome:'Profissional QA'},servico:{id:7,nome:'Corte QA'},dataHora:'2026-12-27T09:00:00',duracaoMinutos:45,status:'AGENDADO',comparecimento:'PENDENTE'};
const mime={'.html':'text/html','.js':'text/javascript','.css':'text/css','.svg':'image/svg+xml','.json':'application/json','.png':'image/png','.webp':'image/webp','.woff2':'font/woff2'};
(async()=>{
 const server=createServer(async(req,res)=>{
   try {
     const path=new URL(req.url,'http://localhost').pathname;
     if(path.startsWith('/api/')){
       res.setHeader('Content-Type','application/json');
       if(path==='/api/fidelidade/cartao'){
         let body='';for await(const chunk of req)body+=chunk;
         if(req.method!=='POST'||JSON.parse(body).token!==token){res.statusCode=404;return res.end('{}')}
         return res.end(JSON.stringify(data));
       }
       if(path==='/api/barbeiros') return res.end(JSON.stringify([{id:27,nome:'Profissional QA'}]));
       if(path==='/api/servicos') return res.end(JSON.stringify([{id:7,nome:'Corte QA',barbeiroId:27,preco:40,duracaoMinutos:45,ativo:true}]));
       if(path==='/api/agendamentos/dias-sem-horarios') {
         const inicio=new URL(req.url,'http://localhost').searchParams.get('inicio');
         const d=new Date(inicio+'T12:00:00Z'); while(d.getUTCDay()!==1)d.setUTCDate(d.getUTCDate()+1);
         return res.end(JSON.stringify([d.toISOString().slice(0,10)]));
       }
       if(path==='/api/agendamentos/disponiveis') return res.end(JSON.stringify(['09:00:00','11:00:00']));
       if(path==='/api/agendamentos'&&req.method==='GET') return res.end(JSON.stringify([ficha,{...ficha,id:811,dataHora:'2026-12-27T10:00:00',comparecimento:'REALIZADO',comparecimentoEm:'2026-12-27T13:00:00Z'}]));
       if(path==='/api/agendamentos/fidelizacao') return res.end(JSON.stringify([{...ficha,ultimoAgendamento:'2026-12-27',frequenciaRetornoDias:null,proximoLembrete:null}]));
       if(path==='/api/fidelidade/atendimentos/810/cartao') return res.end(JSON.stringify(data));
       if(path==='/api/fidelidade/atendimentos/810/compartilhar'&&req.method==='POST') return res.end(JSON.stringify({token,cartao:data}));
       if(path==='/api/agendamentos'&&req.method==='POST'){
         let body='';for await(const chunk of req)body+=chunk;
         const pedido=JSON.parse(body);
         if(pedido.nomeCliente!=='Cliente QA Design'){res.statusCode=400;return res.end('{}')}
         return res.end(JSON.stringify({status:'AGENDADO',duracaoMinutos:45}));
       }
       return res.end('[]');
     }
     const file=resolve(root,'.'+(path==='/'||path==='/admin/painel'?'/index.html':path));
     if(!file.startsWith(root+sep)){res.statusCode=403;return res.end()}
     res.setHeader('Content-Type',mime[extname(file)]||'application/octet-stream');
     res.end(await readFile(file));
   }catch{res.statusCode=404;res.end()}
 });
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const origin='http://127.0.0.1:'+server.address().port;
 const cfg=await readFile('src/app/utils/cartao-fidelidade-config.ts','utf8');
 const flag=cfg.match(/CARTAO_FIDELIDADE_ATIVO:\s*boolean\s*=\s*(true|false);/);
 assert.ok(flag,'flag do cartão ausente');
 const cartaoAtivo=flag[1]==='true';
 let browser;
 try {
  browser=await chromium.launch({headless:true,channel:'chrome',args:['--no-sandbox']});
  await mkdir('qa-cartao-screenshots',{recursive:true});
  for(const width of [320,390,768,1440]){
   const page=await browser.newPage({viewport:{width,height:1000},deviceScaleFactor:1});
   await page.route('**/*',route=>route.request().url().startsWith(origin)?route.continue():route.abort());
   const consultas=[];
   page.on('request',r=>{if(new URL(r.url()).pathname==='/api/fidelidade/cartao') consultas.push(r.url());});
   await page.goto(origin+'/#cartao='+token,{waitUntil:'domcontentloaded'});
   await page.locator('#alquimista-startup').waitFor({state:'detached',timeout:30000});
   if(!cartaoAtivo){
    await page.getByText('O cartão fidelidade está temporariamente indisponível.',{exact:true}).waitFor();
    assert.equal(await page.locator('app-cartao-fidelidade').count(),0);
    assert.deepEqual(consultas,[]);
    assert.equal(new URL(page.url()).hash,'');
    await page.close();
    console.log('PASS pausa do cartão privado '+width+'px');
    continue;
   }
   const card=page.locator('app-cartao-fidelidade .cartao');
   await card.waitFor({state:'visible',timeout:30000});
   const component=page.locator('app-cartao-fidelidade');
   await component.getByText('6 de 10',{exact:true}).waitFor();
   assert.equal(await card.locator('.recompensa').innerText(),'11\nGRÁTIS');
   assert.ok((await card.locator('h3').innerText()).includes('Sua fidelidade'));
   assert.ok((await card.locator('.nome-cliente').innerText()).includes('Nome:'));
   assert.equal(await card.locator('.carimbo').count(),11);
   assert.equal(await card.locator('.carimbo.concluido').count(),6);
   assert.equal(await card.locator('.recompensa').count(),1);
   assert.equal(await component.locator('[role=progressbar]').getAttribute('aria-valuenow'),'6');
   await card.scrollIntoViewIfNeeded();
   await page.waitForFunction(()=>{const i=document.querySelector('app-cartao-fidelidade img');return i?.complete&&i?.naturalWidth>0});
   assert.ok(await card.evaluate(el=>{
     const r=el.getBoundingClientRect(),hit=document.elementFromPoint(r.left+r.width/2,Math.min(innerHeight-1,r.top+r.height/2));
     return hit===el||el.contains(hit);
   }),'cartão coberto por outro elemento');
   const layout=await card.evaluate(el=>({
      bounds:el.getBoundingClientRect().toJSON(),width:innerWidth,
      scrollWidth:el.scrollWidth,clientWidth:el.clientWidth,
      background:getComputedStyle(el).backgroundColor,border:getComputedStyle(el).borderColor,
      logo:el.querySelector('img').complete&&el.querySelector('img').naturalWidth>0,
      circles:[...el.querySelectorAll('.carimbo')].map(x=>x.getBoundingClientRect().toJSON())
   }));
   assert.equal(layout.background,'rgb(24, 22, 20)');
   assert.equal(layout.border,'rgb(199, 155, 80)');
   assert.ok(layout.logo,'logo não carregou');
   assert.ok(layout.bounds.left>=-1&&layout.bounds.right<=width+1,'cartão fora do viewport '+width);
   assert.ok(layout.scrollWidth<=layout.clientWidth+1,'overflow no cartão '+width);
   for(const circle of layout.circles)assert.ok(circle.left>=layout.bounds.left&&circle.right<=layout.bounds.right&&Math.abs(circle.width-circle.height)<=1,'carimbo cortado ou deformado');
   await card.screenshot({path:'qa-cartao-screenshots/cartao-'+width+'.png'});
   await page.close();
   console.log('PASS cartão responsivo '+width+'px');
  }
  // Fluxo real do Angular, incluindo submit, estado de sucesso e rolagem no mobile.
  const booking=await browser.newPage({viewport:{width:390,height:900},deviceScaleFactor:1});
  await booking.addInitScript(()=>{
    const original=Element.prototype.scrollIntoView;
    window.__rolagensResultado=[];
    Element.prototype.scrollIntoView=function(options){
      if(this.classList.contains('resultado-reserva')) window.__rolagensResultado.push(options);
      return original.call(this,options);
    };
  });
  await booking.route('**/*',route=>route.request().url().startsWith(origin)?route.continue():route.abort());
  await booking.goto(origin,{waitUntil:'domcontentloaded'});
  await booking.locator('#alquimista-startup').waitFor({state:'detached',timeout:30000});
  await booking.getByRole('button',{name:/Corte QA/}).click();
  const consultaMes = booking.waitForResponse(r => r.url().includes('/api/agendamentos/dias-sem-horarios') && r.ok());
  await booking.locator('input[formcontrolname=data]').click();
  await consultaMes;
  await booking.getByText('Escolha uma data disponível.',{exact:true}).waitFor();
  const proximoMes=booking.waitForResponse(r=>r.url().includes('/api/agendamentos/dias-sem-horarios')&&r.ok());
  await booking.getByRole('button',{name:'Next month'}).click();
  await proximoMes;
  await booking.getByText('Escolha uma data disponível.',{exact:true}).waitFor();
  const datasLotadas=await (await proximoMes).json();
  const dataLotada=new Date(datasLotadas[0]+'T12:00:00');
  const rotulo=dataLotada.toLocaleDateString('pt-BR',{day:'numeric',month:'long',year:'numeric'});
  const indisponivel=booking.locator('button.mat-calendar-body-cell.dia-sem-horarios.mat-calendar-body-disabled').filter({hasText:String(dataLotada.getDate())}).and(booking.locator('[aria-label="'+rotulo+'"]'));
  await indisponivel.waitFor();
  assert.equal(await indisponivel.getAttribute('aria-disabled'),'true');
  assert.equal(await indisponivel.isEnabled(),false);
  await booking.getByText('Datas riscadas estão indisponíveis.',{exact:true}).waitFor();
  await booking.screenshot({path:'qa-cartao-screenshots/calendario-indisponivel-390.png'});
  await booking.locator('button.mat-calendar-body-cell:not(.mat-calendar-body-disabled):not([aria-disabled=true])').first().click();
  await booking.getByRole('button',{name:'09:00',exact:true}).click();
  await booking.locator('input[formcontrolname=nomeCliente]').fill('Cliente QA Design');
  await booking.locator('input[formcontrolname=telefoneCliente]').fill('86999990000');
  assert.equal(await booking.locator('.resultado-reserva').count(),0);
  await booking.getByRole('button',{name:'Confirmar agendamento'}).click();
  const result=booking.locator('.resultado-reserva');
  await result.getByText('Agendamento confirmado',{exact:true}).waitFor({timeout:30000});
  if(cartaoAtivo) await result.locator('.nome-cliente').getByText('Cliente QA Design',{exact:true}).waitFor();
  else assert.equal(await result.locator('app-cartao-fidelidade').count(),0);
  await booking.waitForFunction(()=>window.__rolagensResultado.some(r=>r?.behavior==='smooth'&&r?.block==='start'));
  assert.equal(await result.locator('.carimbo.concluido').count(),0);
  await booking.waitForFunction(()=>{
    const r=document.querySelector('.resultado-reserva').getBoundingClientRect();
    return r.top>=-2&&r.top<innerHeight/2;
  });
  assert.equal(await booking.evaluate(()=>localStorage.getItem('alquimista.reservas.v1').includes('Cliente QA Design')),false);
  if(cartaoAtivo) await result.locator('.cartao').screenshot({path:'qa-cartao-screenshots/cartao-nome-reserva-390.png'});
  else await result.screenshot({path:'qa-cartao-screenshots/comprovante-sem-cartao-390.png'});
  console.log('PASS reserva simulada, nome preservado no cartão e rolagem suave');
  await booking.close();
  // Agenda e compartilhamento: navegador real com cliente, autenticação e API fictícios.
  for(const width of [320,390,768,1440]){
    const admin=await browser.newPage({viewport:{width,height:950},timezoneId:'America/Fortaleza',acceptDownloads:true});
    await admin.clock.setFixedTime(new Date('2026-12-27T18:00:00Z'));
    if(width===1440) await admin.context().grantPermissions(['clipboard-read','clipboard-write'],{origin});
    let clipQA;
    if(width===1440) await admin.exposeFunction('reportarClipboardQA',valor=>{clipQA=valor});
    await admin.addInitScript(({native,width})=>{
      localStorage.setItem('jwt','qa.'+btoa(JSON.stringify({sub:'qa',role:'ADMIN',exp:2000000000}))+'.mock');
      localStorage.setItem('role','ADMIN');
      Object.defineProperty(navigator,'canShare',{configurable:true,value:d=>native && d.files?.[0]?.type==='image/png'});
      Object.defineProperty(navigator,'share',{configurable:true,value:async d=>{window.__envioQA={name:d.files[0].name,size:d.files[0].size,type:d.files[0].type,text:d.text}}});
      if(width===320) Object.defineProperty(window,'ClipboardItem',{configurable:true,value:undefined});
      if(width===390) Object.defineProperty(navigator.clipboard,'write',{configurable:true,value:async()=>{throw new DOMException('QA permissão recusada','NotAllowedError')}});
      if(width===1440){
        const escrever=navigator.clipboard.write.bind(navigator.clipboard);
        Object.defineProperty(navigator.clipboard,'write',{configurable:true,value:async itens=>{
          await escrever(itens);
          const arquivos=await navigator.clipboard.read();
          const png=await arquivos[0].getType('image/png');
          const bytes=new Uint8Array(await png.arrayBuffer());
          await window.reportarClipboardQA({type:png.type,size:png.size,magic:[...bytes.slice(0,8)]});
        }});
      }
    },{native:width===390,width});
    await admin.route('**/*',route=>route.request().url().startsWith(origin)?route.continue():route.abort());
    const loteChamadas=[];
    if(width===768){
      let reservas=[ficha,{...ficha,id:811,dataHora:'2026-12-27T10:00:00',comparecimento:'REALIZADO',comparecimentoEm:'2026-12-27T13:00:00Z'},
        {...ficha,id:813,dataHora:'2026-12-27T11:00:00',cliente:{...ficha.cliente,nome:'Cliente QA Falha'}},
        {...ficha,id:814,dataHora:'2026-12-27T12:00:00',cliente:{...ficha.cliente,nome:'Cliente QA Desmarcado'}},
        {...ficha,id:815,dataHora:'2026-12-27T18:00:00',cliente:{...ficha.cliente,nome:'Cliente QA Futuro'}}];
      await admin.route(origin+'/api/agendamentos',route=>route.fulfill({json:reservas}));
      await admin.route(origin+'/api/fidelidade/atendimentos/*',async route=>{
        if(route.request().method()!=='PATCH') return route.fallback();
        const id=Number(new URL(route.request().url()).pathname.split('/').pop());
        const body=route.request().postDataJSON();loteChamadas.push({id,body});
        if(id===813) return route.fulfill({status:409,json:{erro:'Conflito QA'}});
        reservas=reservas.map(a=>a.id===id?{...a,comparecimento:'REALIZADO',comparecimentoEm:'2026-12-27T18:00:00Z'}:a);
        return route.fulfill({json:reservas.find(a=>a.id===id)});
      });
    }
    await admin.goto(origin+'/admin/painel',{waitUntil:'domcontentloaded'});
    await admin.locator('#alquimista-startup').waitFor({state:'detached',timeout:30000});
    const ag=admin.locator('.agendamentos-list .agendamento-card').first();
    await ag.waitFor({timeout:30000});
    const grupo=ag.getByRole('group',{name:'Confirmar comparecimento'});
    const realizado=grupo.getByRole('button',{name:'Realizado',exact:true});
    await realizado.waitFor();
    const nao=grupo.getByRole('button',{name:'Não realizado',exact:true});
    assert.equal(await nao.isVisible(),true);
    assert.equal(await ag.getByRole('button',{name:'Reagendar',exact:true}).isVisible(),false);
    await ag.evaluate(el=>el.scrollIntoView({block:'center',behavior:'instant'}));
    await admin.waitForFunction(()=>{const el=document.querySelector('.agendamentos-list .agendamento-card');const r=el?.getBoundingClientRect();if(!r)return false;const hit=document.elementFromPoint(r.left+r.width/2,r.top+r.height/2);return hit===el||el.contains(hit);});
    assert.ok(await ag.evaluate(el=>{
      const r=el.getBoundingClientRect();
      return r.left>=-1 && r.right<=innerWidth+1 && el.scrollWidth<=el.clientWidth+2 &&
        [...el.querySelectorAll('.ag-confirmacoes button')].every(b=>b.getBoundingClientRect().height>=44);
    }),'overflow/tamanho de toque na agenda '+width);
    await ag.screenshot({path:'qa-cartao-screenshots/agenda-acoes-'+width+'.png'});
    await ag.locator('summary').focus();
    await admin.keyboard.press('Enter');
    if(cartaoAtivo) await ag.getByRole('button',{name:'Resgatar corte grátis'}).waitFor();
    else assert.equal(await ag.getByRole('button',{name:'Resgatar corte grátis'}).count(),0);
    await ag.getByRole('button',{name:'Cancelar reserva'}).waitFor();
    await ag.locator('summary').click();
    assert.equal(await ag.getByRole('button',{name:'Cancelar reserva'}).isVisible(),false);
    const lote=admin.getByRole('region',{name:'Confirmação em lote'});
    await lote.getByRole('checkbox',{name:'Selecionar todos os elegíveis'}).waitFor();
    assert.equal(await lote.getByRole('button',{name:'Confirmar selecionados'}).isEnabled(),false);
    if(width===768){
      await lote.getByRole('checkbox',{name:'Selecionar todos os elegíveis'}).check();
      await lote.getByText('3 de 3 selecionados',{exact:true}).waitFor();
      const desmarcar=admin.getByRole('checkbox',{name:/Selecionar atendimento de Cliente QA Desmarcado/});
      await desmarcar.uncheck();
      await lote.getByText('2 de 3 selecionados',{exact:true}).waitFor();
      assert.equal(await admin.getByRole('checkbox',{name:/Selecionar atendimento de Cliente QA Futuro/}).count(),0);
      await lote.screenshot({path:'qa-cartao-screenshots/confirmacao-lote-768.png'});
      admin.once('dialog',d=>d.accept());
      await lote.getByRole('button',{name:'Confirmar selecionados'}).click();
      await admin.getByText(/1 atendimento\(s\) confirmado\(s\).*1 não confirmado/).waitFor();
      assert.deepEqual(loteChamadas,[{id:810,body:{decisao:'REALIZADO',resgate:false}},{id:813,body:{decisao:'REALIZADO',resgate:false}}]);
      await lote.getByText('1 de 2 selecionados',{exact:true}).waitFor();
      assert.equal(await desmarcar.isChecked(),false);
      console.log('PASS seleção em lote, desmarcação e falha parcial sem crédito indevido');
    }
    const menu=admin.getByRole('button',{name:'Fidelização',exact:true});
    if(!await menu.isVisible()) await admin.getByRole('button',{name:'Menu administrativo'}).click();
    await menu.click();
    await admin.getByRole('button',{name:/Todos os clientes/}).click();
    if(!cartaoAtivo){
      await admin.locator('app-fidelizacao .cliente').first().waitFor();
      assert.equal(await admin.getByRole('button',{name:'Cartão fidelidade',exact:true}).count(),0);
      assert.equal(await admin.locator('app-fila-cartoes').count(),0);
      assert.ok(await admin.locator('app-fidelizacao .cliente .whatsapp').first().isVisible());
      await admin.close();
      console.log('PASS agenda e fidelização sem cartão, fila ou resgate '+width+'px');
      continue;
    }
    await admin.getByRole('button',{name:'Cartão fidelidade',exact:true}).click();
    await admin.getByRole('button',{name:'Preparar cartão para WhatsApp'}).waitFor();
    admin.once('dialog',d=>d.accept());
    await admin.getByRole('button',{name:'Preparar cartão para WhatsApp'}).click();
    const baixar=admin.getByRole('button',{name:'Baixar imagem (PNG)'});
    await baixar.waitFor({timeout:15000});
    const link=admin.getByRole('link',{name:'Abrir conversa no WhatsApp'});
    const href=new URL(await link.getAttribute('href'));
    assert.equal(href.origin,'https://wa.me');
    assert.equal(href.pathname,'/5586999990000');
    assert.ok(href.searchParams.get('text').includes('6 de 10 carimbos'));
    assert.ok(href.searchParams.get('text').includes('#cartao='));
    const share=admin.getByRole('button',{name:'Compartilhar imagem e mensagem'});
    assert.equal(await share.isVisible(),width===390);
    const direto=admin.getByRole('button',{name:'Copiar imagem e abrir WhatsApp'});
    assert.equal(await direto.isVisible(),width!==320);
    if(width===390){
      await direto.click();
      await admin.getByText('Não foi possível copiar a imagem.',{exact:false}).waitFor();
      assert.equal(new URL(admin.url()).origin,origin);
      assert.equal(await baixar.isVisible(),true);
      await share.click();
      const d=await admin.evaluate(()=>window.__envioQA);
      assert.equal(d.type,'image/png');assert.equal(d.name,'cartao-fidelidade-alquimista.png');assert.ok(d.size>20000);assert.ok(d.text.includes('6 de 10 carimbos'));
      const downloadPromise=admin.waitForEvent('download');
      await baixar.click();
      const download=await downloadPromise;
      assert.equal(download.suggestedFilename(),'cartao-fidelidade-alquimista.png');
      const bytes=await readFile(await download.path());
      assert.equal(bytes.subarray(0,8).toString('hex'),'89504e470d0a1a0a');
      assert.equal(bytes.readUInt32BE(16),1200);
      await download.saveAs('qa-cartao-screenshots/cartao-compartilhado.png');
      await admin.locator('.cartao-area').screenshot({path:'qa-cartao-screenshots/envio-cartao-390.png'});
      await admin.getByRole('button',{name:'Fechar cartão'}).click();
      await baixar.waitFor({state:'hidden',timeout:5000});
    }
    if(width===1440){
      await admin.locator('.cartao-area').screenshot({path:'qa-cartao-screenshots/envio-direto-1440.png'});
      await admin.route('https://wa.me/**',route=>route.fulfill({status:200,contentType:'text/html',body:'<html>WhatsApp simulado</html>'}));
      await Promise.all([admin.waitForURL(url=>url.origin==='https://wa.me'&&url.pathname===href.pathname),direto.click()]);
      assert.equal(new URL(admin.url()).searchParams.get('text'),href.searchParams.get('text'));
      assert.equal(clipQA.type,'image/png');assert.ok(clipQA.size>20000);
      assert.deepEqual(clipQA.magic,[137,80,78,71,13,10,26,10]);
      console.log('PASS clipboard real de PNG, conversa direta e mensagem simulada');
    }
    await admin.close();
    console.log('PASS agenda, menu de ações e imagem para WhatsApp '+width+'px');
  }
  if(cartaoAtivo){
  // Fila: três clientes fictícios, seleção parcial, dois PNGs e destinos independentes.
  const filaPage=await browser.newPage({viewport:{width:390,height:950},timezoneId:'America/Fortaleza',acceptDownloads:true});
  await filaPage.clock.setFixedTime(new Date('2026-12-27T18:00:00Z'));
  const filaCtx=filaPage.context();
  await filaCtx.route('https://wa.me/**',route=>route.fulfill({status:200,contentType:'text/html',body:'<html>WhatsApp simulado - fila</html>'}));
  await filaPage.route('**/*',route=>route.request().url().startsWith(origin)?route.continue():route.abort());
  await filaPage.addInitScript(()=>{
    localStorage.setItem('jwt','qa.'+btoa(JSON.stringify({sub:'qa-fila',role:'ADMIN',exp:2000000000}))+'.mock');
    localStorage.setItem('role','ADMIN');
    Object.defineProperty(navigator.clipboard,'write',{configurable:true,value:async itens=>{
      const png=await itens[0].getType('image/png');
      window.__filaPNG=Array.from(new Uint8Array(await png.arrayBuffer()));
    }});
  });
  const filaClientes=[
    {...ficha,id:820,cliente:{nome:'Ana QA Fila',telefone:'86999990001'},ultimoAgendamento:'2026-12-27',frequenciaRetornoDias:null,proximoLembrete:null},
    {...ficha,id:821,cliente:{nome:'Bruno QA Fila',telefone:'86999990002'},ultimoAgendamento:'2026-12-27',frequenciaRetornoDias:null,proximoLembrete:null},
    {...ficha,id:822,cliente:{nome:'Clara QA Fila',telefone:'86999990003'},ultimoAgendamento:'2026-12-27',frequenciaRetornoDias:null,proximoLembrete:null}
  ];
  await filaPage.route(origin+'/api/agendamentos/fidelizacao',route=>route.fulfill({json:filaClientes}));
  const filaChamadas=[];
  await filaPage.route(origin+'/api/fidelidade/atendimentos/*/compartilhar',route=>{
    const id=Number(new URL(route.request().url()).pathname.split('/').at(-2));
    filaChamadas.push(id);
    const carimbos=id===820?2:8;
    return route.fulfill({json:{token:(id===820?'b':'c').repeat(43),cartao:{...data,carimbos,totalRealizados:carimbos,faltam:10-carimbos}}});
  });
  const abrirFidelizacao=async()=>{
    const menu=filaPage.getByRole('button',{name:'Fidelização',exact:true});
    if(!await menu.isVisible()) await filaPage.getByRole('button',{name:'Menu administrativo'}).click();
    await menu.click();
    await filaPage.getByRole('button',{name:/Todos os clientes/}).click();
  };
  await filaPage.goto(origin+'/admin/painel',{waitUntil:'domcontentloaded'});
  await filaPage.locator('#alquimista-startup').waitFor({state:'detached',timeout:30000});
  await abrirFidelizacao();
  const filaPainel=filaPage.getByRole('region',{name:'Envio de cartões em lote'});
  await filaPainel.getByRole('checkbox',{name:'Selecionar todos os elegíveis'}).check();
  await filaPainel.getByText('3 de 3 selecionados',{exact:true}).waitFor();
  await filaPage.getByRole('checkbox',{name:'Selecionar cartão de Clara QA Fila'}).uncheck();
  await filaPainel.getByText('2 de 3 selecionados',{exact:true}).waitFor();
  filaPage.once('dialog',d=>d.accept());
  await filaPainel.getByRole('button',{name:'Iniciar fila de envio'}).click();
  assert.deepEqual(filaChamadas,[],'não rotacionar links antes de preparar individualmente');
  await filaPainel.getByText('Ana QA Fila',{exact:true}).waitFor();
  await filaPainel.getByRole('button',{name:'Preparar cartão deste cliente'}).click();
  await filaPainel.locator('.carimbo.concluido').first().waitFor();
  assert.equal(await filaPainel.locator('.carimbo.concluido').count(),2);
  await filaPainel.locator('.nome-cliente').getByText('Ana QA Fila',{exact:true}).waitFor();
  const [popupA]=await Promise.all([filaCtx.waitForEvent('page'),filaPainel.getByRole('button',{name:'Copiar cartão e abrir WhatsApp'}).click()]);
  await popupA.waitForURL(url=>url.origin==='https://wa.me'&&url.pathname==='/5586999990001');
  const msgA=new URL(popupA.url()).searchParams.get('text');
  assert.ok(msgA.includes('Olá, Ana!')&&msgA.includes('2 de 10 carimbos')&&msgA.includes('b'.repeat(43)));
  const pngA=Buffer.from(await filaPage.evaluate(()=>window.__filaPNG));assert.equal(pngA.subarray(0,8).toString('hex'),'89504e470d0a1a0a');
  await popupA.close();
  await filaPainel.getByRole('button',{name:'Confirmar envio e avançar'}).click();
  await filaPainel.getByText('Bruno QA Fila',{exact:true}).waitFor();
  await filaPainel.getByRole('button',{name:'Pausar fila'}).click();
  await filaPainel.getByText('Fila pausada. Retome nesta aba para continuar.').waitFor();
  const salvo=await filaPage.evaluate(()=>Object.keys(sessionStorage).filter(k=>k.startsWith('alquimista.fila-cartoes.v1.')).map(k=>sessionStorage.getItem(k)).join(''));
  assert.ok(salvo.includes('CONFIRMADO')&&salvo.includes('PENDENTE')&&!salvo.includes('Ana')&&!salvo.includes('8699999')&&!salvo.includes('b'.repeat(43)));
  await filaPage.reload({waitUntil:'domcontentloaded'});
  await filaPage.locator('#alquimista-startup').waitFor({state:'detached',timeout:30000});
  await abrirFidelizacao();
  await filaPainel.getByRole('button',{name:'Retomar fila'}).click();
  await filaPainel.getByText('Bruno QA Fila',{exact:true}).waitFor();
  await filaPainel.getByRole('button',{name:'Preparar cartão deste cliente'}).click();
  await filaPainel.locator('.nome-cliente').getByText('Bruno QA Fila',{exact:true}).waitFor();
  assert.equal(await filaPainel.locator('.carimbo.concluido').count(),8);
  const [popupB]=await Promise.all([filaCtx.waitForEvent('page'),filaPainel.getByRole('button',{name:'Copiar cartão e abrir WhatsApp'}).click()]);
  await popupB.waitForURL(url=>url.origin==='https://wa.me'&&url.pathname==='/5586999990002');
  const msgB=new URL(popupB.url()).searchParams.get('text');
  assert.ok(msgB.includes('Olá, Bruno!')&&msgB.includes('8 de 10 carimbos')&&msgB.includes('c'.repeat(43))&&!msgB.includes('Ana'));
  const pngB=Buffer.from(await filaPage.evaluate(()=>window.__filaPNG));assert.equal(pngB.subarray(0,8).toString('hex'),'89504e470d0a1a0a');
  assert.ok(!pngA.equals(pngB),'cada destinatário deve receber bytes distintos do PNG');
  await popupB.close();
  await filaPainel.getByRole('button',{name:'Confirmar envio e avançar'}).click();
  await filaPainel.getByText('Fila concluída: 2 envios confirmados pelo barbeiro e 0 pulados.').waitFor();
  assert.deepEqual(filaChamadas,[820,821]);
  await filaPainel.getByRole('button',{name:'Concluir fila'}).click();
  await filaPage.close();
  console.log('PASS fila de cartões: seleção parcial, consentimento, dois PNGs e destinos, pausa, recuperação e confirmação manual');
  }
 }finally{await browser?.close();await new Promise(r=>server.close(r))}
})().catch(e=>{console.error(e);process.exitCode=1});
