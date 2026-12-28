'use strict';
const assert = require('node:assert/strict');
async function call(path, method='GET', data, token) {
  const r=await fetch('http://127.0.0.1:8080'+path,{method,headers:{...(data===undefined?{}:{'content-type':'application/json'}),...(token?{authorization:'Bearer '+token}:{})},body:data===undefined?undefined:JSON.stringify(data),signal:AbortSignal.timeout(30000)});
  const raw=await r.text(); let body; try{body=JSON.parse(raw)}catch{body=raw}
  return {status:r.status,body};
}
function check(desc, ok){assert.ok(ok,desc);console.log('PASS '+desc)}
(async()=>{
  const login=async usuario=>{const r=await call('/api/auth/login','POST',{usuario,senha:'qa-fixture-pass'});check('login '+usuario,r.status===200);return r.body.token};
  const staff=await login('qa-staff'), admin=await login('qa-global'), other=await login('qa-admin');
  const list=await call('/api/agendamentos','GET',undefined,staff);
  const rows=list.body.filter(a=>a.cliente.nome==='Cliente QA Cartao').sort((a,b)=>a.dataHora.localeCompare(b.dataHora));
  check('doze reservas pendentes sem carimbo',rows.length===12&&rows.every(a=>a.comparecimento==='PENDENTE'));
  const path=id=>'/api/fidelidade/atendimentos/'+id;
  const mark=(id,decisao='REALIZADO',resgate=false,token=staff)=>call(path(id),'PATCH',{decisao,resgate},token);
  check('escopo de outro barbeiro', (await mark(rows[0].id,'REALIZADO',false,other)).status===403);
  check('resgate sem saldo bloqueado',(await mark(rows[9].id,'REALIZADO',true)).status===409);
  for(let i=0;i<9;i++)check('carimbo '+(i+1),(await mark(rows[i].id)).status===200);
  check('repeticao idempotente',(await mark(rows[0].id)).status===200);
  const cartao=()=>call(path(rows[0].id)+'/cartao','GET',undefined,staff);
  let r=await cartao();check('nove carimbos sem recompensa',r.status===200&&r.body.carimbos===9&&r.body.totalRealizados===9&&r.body.recompensasDisponiveis===0&&r.body.faltam===1);
  check('resgate com nove bloqueado',(await mark(rows[10].id,'REALIZADO',true)).status===409);
  check('decimo pago',(await mark(rows[9].id)).status===200);
  r=await cartao();check('dez carimbos liberam recompensa',r.body.carimbos===10&&r.body.recompensasDisponiveis===1&&r.body.faltam===0);
  check('decimo primeiro gratis',(await mark(rows[10].id,'REALIZADO',true)).status===200);
  r=await mark(rows[11].id,'NAO_REALIZADO');check('ausencia sem carimbo',r.status===200);
  const absent=r.body;
  const correct=(row,decisao,resgate=false,token=admin)=>call(path(row.id)+'/correcao','PATCH',{decisao,resgate,esperadoEm:row.comparecimentoEm,motivo:'QA confirmação corrigida'},token);
  check('funcionario nao corrige',(await correct(absent,'REALIZADO',false,staff)).status===403);
  check('admin vinculado nao corrige alheio',(await correct(absent,'REALIZADO',false,other)).status===403);
  r=await correct(absent,'REALIZADO');check('admin corrige ausencia e credita: HTTP '+r.status+' '+(r.status===200?'':JSON.stringify(r.body)),r.status===200&&r.body.comparecimento==='REALIZADO');
  check('versao antiga nao corrige novamente',(await correct(absent,'REALIZADO')).status===409);
  r=await cartao();check('saldo apos resgate e correcao',r.body.carimbos===1&&r.body.totalRealizados===12);
  const shared=await call(path(rows[0].id)+'/compartilhar','POST',{},staff);
  check('link privado gerado',shared.status===200&&shared.body.token.length===43);
  r=await call('/api/fidelidade/cartao','POST',{token:shared.body.token,telefoneReserva:'11900000881'});
  check('consulta privada autorizada',r.status===200&&r.body.carimbos===1&&!('telefone'in r.body));
  r=await call('/api/fidelidade/cartao','POST',{token:shared.body.token,telefoneReserva:'11900000882'});
  check('telefone divergente recusado',r.status===404);
})().catch(e=>{console.error(e);process.exitCode=1});
