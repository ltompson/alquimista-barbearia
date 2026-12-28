'use strict';
// Executa o Angular real compilado, apenas com API simulada e dados de QA.
const { chromium } = require('playwright');
const { createServer } = require('node:http');
const { readFile, mkdir } = require('node:fs/promises');
const { resolve, extname, sep } = require('node:path');
const assert = require('node:assert/strict');
const root = resolve('dist/barbearia-frontend/browser');
const token='a'.repeat(43);
const data={carimbos:6,totalRealizados:6,recompensasDisponiveis:0,faltam:3,ultimosServicos:[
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
       if(path==='/api/agendamentos/disponiveis') return res.end(JSON.stringify(['09:00:00','11:00:00']));
       if(path==='/api/agendamentos'&&req.method==='GET') return res.end(JSON.stringify([ficha,{...ficha,id:811,dataHora:'2026-12-27T10:00:00',comparecimento:'REALIZADO',comparecimentoEm:'2026-12-27T13:00:00Z'},{...ficha,id:812,dataHora:'2026-12-27T18:00:00'}]));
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
 let browser;
 try {
  browser=await chromium.launch({headless:true,channel:'chrome',args:['--no-sandbox']});
  await mkdir('qa-cartao-screenshots',{recursive:true});
  for(const width of [320,390,768,1440]){
   const page=await browser.newPage({viewport:{width,height:1000},deviceScaleFactor:1});
   await page.route('**/*',route=>route.request().url().startsWith(origin)?route.continue():route.abort());
   await page.goto(origin+'/#cartao='+token,{waitUntil:'domcontentloaded'});
   await page.locator('#alquimista-startup').waitFor({state:'detached',timeout:30000});
   const card=page.locator('app-cartao-fidelidade .cartao');
   await card.waitFor({state:'visible',timeout:30000});
   const component=page.locator('app-cartao-fidelidade');
   await component.getByText('6 de 9',{exact:true}).waitFor();
   assert.equal(await card.locator('.recompensa').innerText(),'10\nGRÁTIS');
   assert.ok((await card.locator('h3').innerText()).includes('Sua fidelidade'));
   assert.ok((await card.locator('.nome-cliente').innerText()).includes('Nome:'));
   assert.equal(await card.locator('.carimbo').count(),10);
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
  await booking.locator('input[formcontrolname=data]').click();
  await booking.locator('button.mat-calendar-body-cell:not(.mat-calendar-body-disabled):not([aria-disabled=true])').first().click();
  await booking.getByRole('button',{name:'09:00',exact:true}).click();
  await booking.locator('input[formcontrolname=nomeCliente]').fill('Cliente QA Design');
  await booking.locator('input[formcontrolname=telefoneCliente]').fill('86999990000');
  assert.equal(await booking.locator('.resultado-reserva').count(),0);
  await booking.getByRole('button',{name:'Confirmar agendamento'}).click();
  const result=booking.locator('.resultado-reserva');
  await result.getByText('Agendamento confirmado',{exact:true}).waitFor({timeout:30000});
  await result.locator('.nome-cliente').getByText('Cliente QA Design',{exact:true}).waitFor();
  await booking.waitForFunction(()=>window.__rolagensResultado.some(r=>r?.behavior==='smooth'&&r?.block==='start'));
  assert.equal(await result.locator('.carimbo.concluido').count(),0);
  await booking.waitForFunction(()=>{
    const r=document.querySelector('.resultado-reserva').getBoundingClientRect();
    return r.top>=-2&&r.top<innerHeight/2;
  });
  assert.equal(await booking.evaluate(()=>localStorage.getItem('alquimista.reservas.v1').includes('Cliente QA Design')),false);
  await result.locator('.cartao').screenshot({path:'qa-cartao-screenshots/cartao-nome-reserva-390.png'});
  console.log('PASS reserva simulada, nome preservado no cartão e rolagem suave');
  await booking.close();
  // Agenda e compartilhamento: navegador real com cliente, autenticação e API fictícios.
  for(const width of [320,390,768,1440]){
    const admin=await browser.newPage({viewport:{width,height:950},timezoneId:'America/Fortaleza',acceptDownloads:true});
    await admin.clock.setFixedTime(new Date('2026-12-27T18:00:00Z'));
    await admin.addInitScript(({native})=>{
      localStorage.setItem('jwt','qa.'+btoa(JSON.stringify({sub:'qa',role:'ADMIN',exp:2000000000}))+'.mock');
      localStorage.setItem('role','ADMIN');
      Object.defineProperty(navigator,'canShare',{configurable:true,value:d=>native && d.files?.[0]?.type==='image/png'});
      Object.defineProperty(navigator,'share',{configurable:true,value:async d=>{window.__envioQA={name:d.files[0].name,size:d.files[0].size,type:d.files[0].type,text:d.text}}});
    },{native:width===390});
    await admin.route('**/*',route=>route.request().url().startsWith(origin)?route.continue():route.abort());
    await admin.goto(origin+'/admin/painel',{waitUntil:'domcontentloaded'});
    await admin.locator('#alquimista-startup').waitFor({state:'detached',timeout:30000});
    const ag=admin.locator('.agendamentos-list .agendamento-card').first();
    await ag.waitFor({timeout:30000});
    const grupo=ag.getByRole('group',{name:'Confirmar comparecimento'});
    const realizado=grupo.getByRole('button',{name:'Realizado',exact:true});
    await realizado.waitFor();
    const nao=grupo.getByRole('button',{name:'Não realizado',exact:true});
    assert.equal(await nao.isVisible(),true);
    for (const nome of ['Reagendar','Cancelar reserva','Resgatar corte grátis']) {
      await ag.getByRole('button',{name:nome,exact:true}).waitFor({state:'visible'});
    }
    assert.equal(await ag.locator('details').count(),0);
    await ag.evaluate(el=>el.scrollIntoView({block:'center',behavior:'instant'}));
    await admin.waitForFunction(()=>{const el=document.querySelector('.agendamentos-list .agendamento-card');const r=el?.getBoundingClientRect();if(!r)return false;const hit=document.elementFromPoint(r.left+r.width/2,r.top+r.height/2);return hit===el||el.contains(hit);});
    assert.ok(await ag.evaluate(el=>{
      const r=el.getBoundingClientRect();
      return r.left>=-1 && r.right<=innerWidth+1 && el.scrollWidth<=el.clientWidth+2 &&
        [...el.querySelectorAll('.ag-confirmacoes button,.ag-acoes-secundarias button')].every(b=>b.getBoundingClientRect().height>=44);
    }),'overflow/tamanho de toque na agenda '+width);
    await ag.screenshot({path:'qa-cartao-screenshots/agenda-acoes-'+width+'.png'});
    const futuro=admin.locator('.agendamentos-list .agendamento-card').last();
    await futuro.getByRole('button',{name:'Reagendar',exact:true}).waitFor({state:'visible'});
    await futuro.getByRole('button',{name:'Cancelar reserva',exact:true}).waitFor({state:'visible'});
    assert.equal(await futuro.getByRole('button',{name:'Realizado',exact:true}).count(),0);
    assert.equal(await futuro.getByRole('button',{name:'Resgatar corte grátis',exact:true}).count(),0);
    assert.equal(await futuro.locator('details').count(),0);
    await futuro.evaluate(el=>el.scrollIntoView({block:'center',behavior:'instant'}));
    await futuro.screenshot({path:'qa-cartao-screenshots/agenda-futura-'+width+'.png'});
    const menu=admin.getByRole('button',{name:'Fidelização',exact:true});
    if(!await menu.isVisible()) await admin.getByRole('button',{name:'Menu administrativo'}).click();
    await menu.click();
    await admin.getByRole('button',{name:/Todos os clientes/}).click();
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
    assert.ok(href.searchParams.get('text').includes('6 de 9 carimbos'));
    assert.ok(href.searchParams.get('text').includes('#cartao='));
    const share=admin.getByRole('button',{name:'Compartilhar imagem e mensagem'});
    assert.equal(await share.isVisible(),width===390);
    if(width===390){
      await share.click();
      const d=await admin.evaluate(()=>window.__envioQA);
      assert.equal(d.type,'image/png');assert.equal(d.name,'cartao-fidelidade-alquimista.png');assert.ok(d.size>20000);assert.ok(d.text.includes('6 de 9 carimbos'));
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
    await admin.close();
    console.log('PASS agenda, ações visíveis e imagem para WhatsApp '+width+'px');
  }
 }finally{await browser?.close();await new Promise(r=>server.close(r))}
})().catch(e=>{console.error(e);process.exitCode=1});
