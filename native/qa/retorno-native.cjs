'use strict';
// Executado somente dentro da rede interna descartável do run.sh.
const assert=require('node:assert/strict');
const origin='http://127.0.0.1:8080';
const keys={p256dh:'BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4',auth:'BTBZMqHH6r4Tts7J_aSIgg'};
let count=0;
async function call(path,method='GET',data,token){
 const r=await fetch(origin+path,{method,headers:{...(data===undefined?{}:{'content-type':'application/json'}),...(token?{authorization:'Bearer '+token}:{})},body:data===undefined?undefined:JSON.stringify(data),signal:AbortSignal.timeout(30000)});
 const raw=await r.text();let body;try{body=JSON.parse(raw)}catch{body=raw}
 return {status:r.status,body};
}
function check(name,cond){assert.ok(cond,name);count++;console.log('PASS '+name);}
const list=async token=>(await call('/api/notificacoes/dispositivos','GET',undefined,token)).body;
async function waitAccepted(token){
 for(let i=0;i<60;i++){const rows=await list(token);if(Array.isArray(rows)&&rows.some(x=>x.ultimoStatus==='ACEITO_PELO_PROVEDOR'))return true;await new Promise(r=>setTimeout(r,250));}return false;
}
(async()=>{
 const users={};
 const marcos=process.argv.includes('--marcos');
 const recorrencia=process.argv.includes('--recorrencia')||marcos;
 for(const suffix of ['a','b']){
   let r=await call('/api/auth/login','POST',{usuario:'qa-retorno-'+suffix,senha:'qa-fixture-pass'});
   check('login retorno '+suffix,r.status===200&&!!r.body.token);
   users[suffix]=r.body.token;
   if(recorrencia) continue;
   r=await call('/api/notificacoes/dispositivos','POST',{endpoint:'https://fcm.googleapis.com/fcm/send/retorno-'+suffix,nome:'QA retorno',novos:false,cancelamentos:false,reagendamentos:false,...keys,exibirCliente:suffix==='a'},users[suffix]);
   check('inscricao retorno '+suffix,r.status===204);
 }
 if(marcos){
   const r=await call('/api/agendamentos','GET',undefined,users.a);
   check('agenda aciona marco sem frequencia',r.status===200);
   check('marco aceito pelo mock',await waitAccepted(users.a));
   let legado;
   for(let i=0;i<12;i++){
     const f=await call('/api/agendamentos/fidelizacao','GET',undefined,users.a);
     legado=Array.isArray(f.body)?f.body.find(x=>x.cliente.nome==='Cliente Retorno Legado'):null;
     if(legado?.ultimoAvisoAceito)break;
     await new Promise(r=>setTimeout(r,250));
   }
   check('aceitacao persistida sem atribuir frequencia',!!legado?.ultimoAvisoAceito&&legado.frequenciaRetornoDias===null&&legado.proximoLembrete===null);
   check('B nao recebeu marco de A',(await list(users.b)).every(x=>x.ultimoStatus===null));
   await call('/api/agendamentos','GET',undefined,users.a);
   console.log('QA_MARCOS_PASS '+count);return;
 }
 if(recorrencia){
   for(const suffix of ['a','b']){
     check('status zerado antes do segundo ciclo '+suffix,(await list(users[suffix])).every(x=>x.ultimoStatus===null));
     const r=await call('/api/agendamentos','GET',undefined,users[suffix]);
     check('agenda consultada no segundo ciclo '+suffix,r.status===200);
     check('segundo lembrete aceito '+suffix,await waitAccepted(users[suffix]));
     await call('/api/agendamentos','GET',undefined,users[suffix]);
   }
   console.log('QA_RECORRENCIA_PASS '+count);
   return;
 }
 let r=await call('/api/agendamentos','GET',undefined,users.a);
 check('agenda A isolada',r.status===200&&r.body.length===6&&r.body.every(x=>x.barbeiro.nome==='QA Retorno A'));
 check('lembrete A aceito pelo mock',await waitAccepted(users.a));
 check('B ainda nao recebeu',(await list(users.b)).every(x=>x.ultimoStatus===null));
 r=await call('/api/agendamentos','GET',undefined,users.b);
 check('agenda B isolada',r.status===200&&r.body.length===1&&r.body.every(x=>x.barbeiro.nome==='QA Retorno B'));
 check('lembrete B aceito pelo mock',await waitAccepted(users.b));
 await call('/api/agendamentos','GET',undefined,users.a);
 await call('/api/agendamentos','GET',undefined,users.b);
 const barbeiros=(await call('/api/barbeiros')).body;
 const b=barbeiros.find(x=>x.nome==='QA Retorno A');
 const s=(await call('/api/servicos')).body.find(x=>x.barbeiroId===b.id);
 check('catalogo da fixture retorno',!!b&&!!s);
 const d=new Date();d.setUTCDate(d.getUTCDate()+1);while(d.getUTCDay()!==1)d.setUTCDate(d.getUTCDate()+1);
 const date=d.toISOString().slice(0,10);
 const req={nomeCliente:'Cliente QA Frequencia',telefoneCliente:'11900000919',barbeiroId:b.id,servicoId:s.id,dataHora:date+'T10:00:00',frequenciaRetornoDias:17};
 r=await call('/api/agendamentos','POST',req);check('frequencia invalida rejeitada pela API nativa',r.status===400);
 r=await call('/api/agendamentos','POST',{...req,frequenciaRetornoDias:20});check('frequencia aceita pela API nativa',r.status===200&&r.body.status==='AGENDADO');
 r=await call('/api/agendamentos','GET',undefined,users.a);
 const ag=r.body.find(x=>x.cliente.nome==='Cliente QA Frequencia');
 check('reserva criada na agenda do titular',!!ag);
 r=await call('/api/agendamentos/'+ag.id+'/reagendar','POST',{...req,dataHora:date+'T11:00:00',frequenciaRetornoDias:undefined},users.a);
 check('reagendamento nativo',r.status===200&&r.body.status==='AGENDADO'&&r.body.id!==ag.id);
 console.log('QA_RETORNO_PASS '+count);
})().catch(e=>{console.error('QA_RETORNO_FAIL '+e.message);process.exitCode=1;});
