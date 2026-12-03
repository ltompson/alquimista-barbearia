'use strict';
const assert=require('node:assert/strict');
const origin='http://127.0.0.1:8080';
let count=0;
async function call(path,method='GET',data,token){
 const r=await fetch(origin+path,{method,headers:{...(data===undefined?{}:{'content-type':'application/json'}),...(token?{authorization:'Bearer '+token}:{})},body:data===undefined?undefined:JSON.stringify(data),signal:AbortSignal.timeout(30000)});
 const raw=await r.text();let body;try{body=JSON.parse(raw)}catch{body=raw}
 return {status:r.status,body,retryAfter:r.headers.get('retry-after')};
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
 // Configuração autenticada, cadastro e entrega a provedor TLS fictício.
 r=await call('/api/notificacoes/config');check('push config privada',r.status===401||r.status===403);
 r=await call('/api/notificacoes/config','GET',undefined,admin);check('push ativo em runtime nativo',r.status===200&&r.body.habilitado&&Buffer.from(r.body.chavePublica,'base64url').length===65);
 const endpoint=suffix=>'https://fcm.googleapis.com/fcm/send/'+suffix;
 const device=(suffix,nome='QA celular',novos=true,cancelamentos=true,reagendamentos=true)=>({endpoint:endpoint(suffix),nome,novos,cancelamentos,reagendamentos});
 const list=async token=>(await call('/api/notificacoes/dispositivos','GET',undefined,token)).body;
 const waitStatus=async(token,id,status)=>{
   for(let i=0;i<40;i++){const rows=await list(token);if(Array.isArray(rows)&&rows.some(x=>x.id===id&&x.ultimoStatus===status))return true;await new Promise(r=>setTimeout(r,250));}return false;
 };
 const qaKeys={p256dh:'BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4',auth:'BTBZMqHH6r4Tts7J_aSIgg'};
 r=await call('/api/notificacoes/dispositivos','POST',{...device('admin'),...qaKeys,exibirCliente:true},admin);check('push cadastro admin detalhado',r.status===204);
 r=await call('/api/notificacoes/dispositivos','POST',device('staff'),staff);check('push cadastro legado preservado',r.status===204);
 r=await call('/api/notificacoes/dispositivos','POST',{...device('staff'),exibirCliente:true},staff);check('push legado sem chaves nao habilita nome',r.status===204);
 const legacy=(await list(staff))[0];check('push legado sem nome e detalhes',!legacy.detalhesDisponiveis&&!legacy.exibirCliente);
 r=await call('/api/notificacoes/dispositivos','POST',{...device('staff'),...qaKeys,auth:'invalid',exibirCliente:true},staff);check('push chaves invalidas rejeitadas',r.status===400);
 check('push inscricao preservada apos chaves invalidas',(await list(staff)).length===1&&(await list(staff))[0].id===legacy.id&&!(await list(staff))[0].detalhesDisponiveis);
 r=await call('/api/notificacoes/dispositivos','POST',{...device('staff'),...qaKeys,exibirCliente:false},staff);check('push atualiza inscricao antiga',r.status===204);
 const upgraded=await list(staff);check('push atualizacao sem duplicar dispositivo',upgraded.length===1&&upgraded[0].id===legacy.id&&upgraded[0].detalhesDisponiveis&&!upgraded[0].exibirCliente);
 r=await call('/api/notificacoes/dispositivos','POST',device('admin'),staff);check('push endpoint nao pode migrar de conta (HTTP '+r.status+')',r.status===409);
 r=await call('/api/notificacoes/dispositivos','POST',{...device('invalid'),endpoint:'https://localhost/a'},admin);check('push rejeita destino arbitrario',r.status===400);
 let aa=await list(admin),ss=await list(staff);
 check('push listas isoladas sem endpoint',aa.length===1&&ss.length===1&&aa[0].id!==ss[0].id&&!('endpoint' in aa[0])&&!('endpoint' in ss[0])&&aa[0].detalhesDisponiveis&&aa[0].exibirCliente&&ss[0].detalhesDisponiveis&&!ss[0].exibirCliente&&!('auth' in aa[0])&&!('p256dh' in aa[0]));
 const aid=aa[0].id,sid=ss[0].id;
 r=await call('/api/notificacoes/dispositivos/'+aid,'DELETE',undefined,staff);check('push revogacao alheia nao remove',r.status===204&&(await list(admin)).some(x=>x.id===aid));
 r=await call('/api/notificacoes/dispositivos/'+aid+'/teste','POST',{},staff);check('push teste alheio negado',r.status===429);
 r=await call('/api/notificacoes/dispositivos/'+aid+'/teste','POST',{},admin);check('push teste manual aceito',r.status===202);
 check('push assinatura e entrega TLS ao mock',await waitStatus(admin,aid,'ACEITO_PELO_PROVEDOR'));
 r=await call('/api/notificacoes/dispositivos/'+aid+'/teste','POST',{},admin);check('push teste limitado por tempo',r.status===429);
 // Staff nao deve receber reserva de outro barbeiro.
 r=await call('/api/agendamentos','POST',req('09:00:00','11900000031',2));check('push reserva de outro profissional preservada',r.status===200);
 await new Promise(r=>setTimeout(r,800));
 check('push escopo funcionario para outro profissional',(await list(staff))[0].ultimoStatus===null);
 r=await call('/api/agendamentos','POST',req('09:00:00','11900000032',1));check('push reserva proprio profissional preservada',r.status===200);
 check('push evento de nova reserva ao funcionario',await waitStatus(staff,sid,'ACEITO_PELO_PROVEDOR'));
 // Preferencias individuais: notificar ambos os profissionais ao reagendar.
 r=await call('/api/notificacoes/dispositivos','POST',device('staff-reag','QA reagendamento',false,false,true),staff);check('push preferencia exclusiva reagendamento',r.status===204);
 const staffReag=(await list(staff)).find(x=>x.nome==='QA reagendamento');
 r=await call('/api/notificacoes/dispositivos','POST',device('admin-cancel','QA cancelamento',false,true,false),admin);check('push preferencia exclusiva cancelamento',r.status===204);
 const adminCancel=(await list(admin)).find(x=>x.nome==='QA cancelamento');
 r=await call('/api/agendamentos','POST',req('09:15:00','11900000033',1));check('push tentativa com conflito rejeitada',r.status===409);
 const ownBooking=(await call('/api/agendamentos','GET',undefined,admin)).body.find(x=>x.dataHora.startsWith(date+'T09:00')&&x.barbeiro.nome==='QA Barbeiro');
 check('push reserva original localizada',!!ownBooking);
 r=await call('/api/agendamentos/'+ownBooking.id+'/reagendar','POST',req('10:00:00','11900000032',2),admin);
 check('push reagendamento entre profissionais',r.status===200&&r.body.status==='AGENDADO');
 const movedId=r.body.id;
 check('push notifica profissional anterior no reagendamento',await waitStatus(staff,staffReag.id,'ACEITO_PELO_PROVEDOR'));
 check('push preferencia cancelamento nao recebe reagendamento',(await list(admin)).find(x=>x.id===adminCancel.id).ultimoStatus===null);
 r=await call('/api/agendamentos/'+movedId+'/cancelar','PATCH',undefined,admin);check('push cancelamento confirmado',r.status===200&&r.body.status==='CANCELADO');
 check('push evento de cancelamento entregue ao mock',await waitStatus(admin,adminCancel.id,'ACEITO_PELO_PROVEDOR'));
 await call('/api/notificacoes/dispositivos/'+staffReag.id,'DELETE',undefined,staff);
 await call('/api/notificacoes/dispositivos/'+adminCancel.id,'DELETE',undefined,admin);
 r=await call('/api/notificacoes/dispositivos','POST',device('gone','QA expirado',false,false,false),admin);check('push segundo dispositivo',r.status===204);
 let gone=(await list(admin)).find(x=>x.nome==='QA expirado');
 r=await call('/api/notificacoes/dispositivos/'+gone.id+'/teste','POST',{},admin);check('push teste de expirado',r.status===202);
 for(let i=0;i<40&&(await list(admin)).some(x=>x.id===gone.id);i++)await new Promise(r=>setTimeout(r,250));
 check('push 410 remove inscricao',(await list(admin)).every(x=>x.id!==gone.id));
 r=await call('/api/notificacoes/dispositivos','POST',device('retry','QA retry',false,false,false),admin);check('push cadastra retry',r.status===204);
 const retry=(await list(admin)).find(x=>x.nome==='QA retry');
 r=await call('/api/notificacoes/dispositivos/'+retry.id+'/teste','POST',{},admin);check('push teste retry solicitado',r.status===202);
 check('push 503 seguido de 201',await waitStatus(admin,retry.id,'ACEITO_PELO_PROVEDOR'));
 r=await call('/api/notificacoes/dispositivos','POST',device('third','QA terceiro',false,false,false),admin);check('push terceiro dispositivo',r.status===204);
 r=await call('/api/notificacoes/dispositivos','POST',device('fourth','QA quarto'),admin);check('push limite de tres dispositivos',r.status===400);
 r=await call('/api/notificacoes/desativar','POST',{endpoint:endpoint('staff')},staff);check('push desativacao propria',r.status===204&&(await list(staff)).length===0);
 r=await call('/api/notificacoes/dispositivos/'+aid,'DELETE',undefined,admin);check('push revogacao propria',r.status===204&&(await list(admin)).every(x=>x.id!==aid));
 // Contas ficticias: nunca testar recuperacao com credenciais reais.
 const novaSenha='qa-fixture-new-pass-2026';
 const dadosConta={nome:'QA Manutencao',usuario:'qa-manutencao',senha:novaSenha,senhaAtual:'qa-fixture-pass'};
 r=await call('/api/auth/conta/administradores','POST',dadosConta);check('novo admin exige autenticacao',r.status===401||r.status===403);
 r=await call('/api/auth/conta/administradores','POST',dadosConta,staff);check('funcionario nao cria admin',r.status===403);
 r=await call('/api/auth/conta/administradores','POST',dadosConta,admin);check('novo admin independente',r.status===200&&r.body.role==='ADMIN'&&!('senha'in r.body)&&!('codigoRecuperacaoHash'in r.body));
 r=await call('/api/auth/login','POST',{usuario:'qa-manutencao',senha:novaSenha});check('novo admin consegue entrar',r.status===200&&r.body.role==='ADMIN');const manutencao=r.body.token;
 r=await call('/api/auth/conta/recuperacao','POST',{senhaAtual:'errada'},admin);check('codigo exige senha atual',r.status===400);
 r=await call('/api/auth/conta/recuperacao','POST',{senhaAtual:'qa-fixture-pass'},admin);check('codigo gerado na imagem nativa',r.status===200&&typeof r.body.codigo==='string'&&r.body.codigo.length===43);const codigo=r.body.codigo;
 const reset={usuario:'qa-admin',codigo,novaSenha};
 const resets=await Promise.all([call('/api/auth/recuperar-senha','POST',reset),call('/api/auth/recuperar-senha','POST',reset)]);
 check('recuperacao concorrente de uso unico',resets.map(x=>x.status).sort((a,b)=>a-b).join(',')==='204,400');
 r=await call('/api/admin','GET',undefined,admin);check('JWT antigo invalidado',r.status===403||r.status===401);
 r=await call('/api/auth/login','POST',{usuario:'qa-admin',senha:novaSenha});check('login com senha recuperada',r.status===200);const recuperado=r.body.token;
 r=await call('/api/auth/conta/senha','POST',{senhaAtual:novaSenha,novaSenha:'qa-fixture-pass'},recuperado);check('troca autenticada de senha',r.status===204);
 r=await call('/api/admin','GET',undefined,recuperado);check('JWT invalidado apos troca',r.status===403||r.status===401);
 r=await call('/api/admin','GET',undefined,manutencao);check('sessao de outra conta preservada',r.status===200);
 // Apenas fixture descartavel: validar o filtro HTTP real no final, sem reservas adicionais.
 for(const [route,limit] of [['/api/agendamentos',15],['/api/auth/login',30],['/api/auth/recuperar-senha',10]]){
   let hit;
   for(let i=0;i<=limit;i++){
     const attempt=await call(route,'POST',{});
     if(attempt.status===429){hit=attempt;break;}
     assert.ok(attempt.status>=400&&attempt.status<500,'Pedido vazio deve ser rejeitado');
   }
   check('limite HTTP nativo '+route,!!hit&&Number(hit.retryAfter)>=1&&Number(hit.retryAfter)<=60&&typeof hit.body.erro==='string');
 }
 r=await call('/api/servicos');check('catalogo continua disponivel durante limite',r.status===200&&r.body.length===14);
 r=await call('/api/admin','GET',undefined,manutencao);check('admin autenticado continua disponivel',r.status===200);
 console.log('QA_PASS '+count);
})().catch(e=>{console.error('QA_FAIL '+e.message);process.exitCode=1;});