'use strict';
const assert=require('node:assert/strict');
const origin='http://127.0.0.1:8080';
let count=0;
async function call(path,method='GET',data,token){
 const r=await fetch(origin+path,{method,headers:{...(data===undefined?{}:{'content-type':'application/json'}),...(token?{authorization:'Bearer '+token}:{})},body:data===undefined?undefined:JSON.stringify(data),signal:AbortSignal.timeout(30000)});
 const raw=await r.text();let body;try{body=JSON.parse(raw)}catch{body=raw}
 return {status:r.status,body};
}
function check(name,condition){assert.ok(condition,name);count++;console.log('PASS '+name);}
(async()=>{
 let r=await call('/healthz');check('healthz',r.status===200&&r.body==='ok');
 r=await call('/api/servicos');check('catalogo real da fixture',r.status===200&&r.body.length===14&&r.body.some(x=>x.id===1&&x.nome==='Corte social ou degradê'&&x.duracaoMinutos===45));
 r=await call('/api/barbeiros');check('profissionais sem telefone',r.status===200&&r.body.length===2&&r.body.every(x=>!('telefone'in x)));
 r=await call('/api/agendamentos');check('listagem privada sem token',r.status===401||r.status===403);
 r=await call('/api/auth/login','POST',{usuario:'qa-admin',senha:'errada'});check('senha invalida',r.status===401);
 r=await call('/api/auth/login','POST',{usuario:'qa-admin',senha:'qa-fixture-pass'});check('login admin JWT',r.status===200&&r.body.role==='ADMIN'&&typeof r.body.token==='string');const admin=r.body.token;
 r=await call('/api/auth/login','POST',{usuario:'qa-staff',senha:'qa-fixture-pass'});check('login funcionario JWT',r.status===200&&r.body.role==='FUNCIONARIO'&&typeof r.body.token==='string');const staff=r.body.token;
 r=await call('/api/agendamentos/barbeiro/2','GET',undefined,staff);check('escopo funcionario',r.status===403);
 const now=new Date(), day=new Date(Date.UTC(now.getUTCFullYear(),now.getUTCMonth(),now.getUTCDate()+1));
 while(day.getUTCDay()!==1)day.setUTCDate(day.getUTCDate()+1);
 const date=day.toISOString().slice(0,10);
 const available=(service=1)=>call('/api/agendamentos/disponiveis?data='+date+'&barbeiroId=1&servicoId='+service);
 const slot='10:00:00',target='11:00:00';
 r=await available();check('expediente e disponibilidade',r.status===200&&r.body.includes(slot)&&r.body.includes(target)&&!r.body.includes('12:30:00'));
 r=await available(9);check('servico de 120 min nao atravessa almoco ou fechamento',r.status===200&&r.body.includes('10:00:00')&&!r.body.includes('10:05:00')&&r.body.includes('17:00:00')&&!r.body.includes('17:05:00'));
 r=await available(3);check('servico de 15 min aproveita final do turno',r.status===200&&r.body.includes('11:45:00')&&r.body.includes('18:45:00'));
 const req=(time,phone='11900000011',barber=1)=>({nomeCliente:'Cliente QA',telefoneCliente:phone,barbeiroId:barber,servicoId:1,dataHora:date+'T'+time});
 r=await call('/api/agendamentos','POST',req(slot));check('criar reserva sem expor dados pessoais',r.status===200&&r.body.status==='AGENDADO'&&r.body.duracaoMinutos===45&&!('cliente'in r.body)&&!('id'in r.body));
 r=await available();check('horario reservado indisponivel',r.status===200&&!r.body.includes(slot)&&!r.body.includes('10:30:00')&&r.body.includes('10:45:00'));
 r=await available(3);check('intervalo livre de 15 min ao lado de corte de 45 min',r.status===200&&r.body.includes('09:45:00')&&!r.body.includes('09:50:00')&&!r.body.includes('10:40:00')&&r.body.includes('10:45:00'));
 r=await call('/api/agendamentos','POST',req('10:30:00','11900000012'));check('conflito rejeitado',r.status===409);
 r=await call('/api/agendamentos','GET',undefined,admin);check('reserva persistida',r.status===200&&r.body.length===1&&r.body[0].cliente.nome==='Cliente QA');const id=r.body[0].id;
 r=await call('/api/agendamentos/'+id+'/reagendar','POST',req(target));check('reagendamento sem token negado',r.status===401||r.status===403);
 r=await call('/api/agendamentos/'+id+'/reagendar','POST',req(target),admin);check('reagendar autenticado',r.status===200&&r.body.dataHora.startsWith(date+'T11:00')&&r.body.status==='AGENDADO'&&r.body.id!==id);const newId=r.body.id;
 r=await available();check('liberacao antigo e ocupacao novo',r.status===200&&r.body.includes(slot)&&!r.body.includes(target));
 r=await call('/api/agendamentos/'+newId+'/cancelar','PATCH',undefined,admin);check('cancelamento admin',r.status===200&&r.body.status==='CANCELADO');
 r=await available();check('horario cancelado volta a ficar livre',r.status===200&&r.body.includes(target));
 const res=await Promise.all([call('/api/agendamentos','POST',req('14:00:00','11900000021')),call('/api/agendamentos','POST',req('14:30:00','11900000022'))]);
 check('concorrencia apenas uma reserva',res.map(x=>x.status).sort((a,b)=>a-b).join(',')==='200,409');
 r=await call('/api/agendamentos','GET',undefined,admin);check('integridade final',r.status===200&&r.body.filter(x=>x.status==='AGENDADO').length===1&&r.body.filter(x=>x.status==='CANCELADO').length===2);
 console.log('QA_PASS '+count);
})().catch(e=>{console.error('QA_FAIL '+e.message);process.exitCode=1;});