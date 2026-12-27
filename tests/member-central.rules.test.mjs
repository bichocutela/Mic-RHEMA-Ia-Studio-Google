import { readFileSync } from 'node:fs';
import { before, after, test } from 'node:test';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { Timestamp, doc, setDoc, getDoc, getDocs, collection, query, where } from 'firebase/firestore';
let env;
const projectId = 'demo-micrhema-central';
const past = Timestamp.fromMillis(Date.now() - 3600000);
const future = Timestamp.fromMillis(Date.now() + 3600000);
const far = Timestamp.fromMillis(253402214400000);
function post(published, visibleAt, publishAt = visibleAt) {
  return { title: 'Teste', body: 'Conteúdo sintético', category: 'ANNOUNCEMENT', link: '', published,
    highlight: true, publishAt, visibleAt, eventAt: Timestamp.fromMillis(0) };
}
before(async () => {
  env = await initializeTestEnvironment({ projectId, firestore: { rules: readFileSync(process.env.RULES_PATH, 'utf8') } });
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    for (const [id, approved, ibr] of [['member',true,false],['visitor',true,true],['pending',false,false],['revoked',true,false]]) {
      await setDoc(doc(db,'acessos_pendentes',id),{isApproved:approved,isIbr:ibr});
    }
    for (const id of ['member','pending']) await setDoc(doc(db,'member_central_access',id),{allowed:true});
    await setDoc(doc(db,'member_central_access','revoked'),{allowed:false});
    await setDoc(doc(db,'member_central_posts','publicado'),post(true,past));
    await setDoc(doc(db,'member_central_posts','agendado'),post(true,future));
    await setDoc(doc(db,'member_central_posts','rascunho'),post(false,far,past));
  });
});
after(async () => { await env?.cleanup(); });
test('membro aprovado consulta publicações sem índice composto; não vê rascunhos e agenda futura', async () => {
  const db = env.authenticatedContext('member').firestore();
  await assertSucceeds(getDoc(doc(db,'member_central_posts','publicado')));
  await assertFails(getDoc(doc(db,'member_central_posts','agendado')));
  await assertFails(getDoc(doc(db,'member_central_posts','rascunho')));
  await assertSucceeds(getDocs(query(collection(db,'member_central_posts'),where('visibleAt','<=',Timestamp.fromMillis(Date.now()-60000)))));
  await assertFails(getDocs(collection(db,'member_central_posts')));
});
test('visitante IBR, pendente, revogado e anônimo são bloqueados', async () => {
  for (const context of [env.authenticatedContext('visitor'),env.authenticatedContext('pending'),env.authenticatedContext('revoked'),env.unauthenticatedContext()]) {
    const db = context.firestore();
    await assertFails(getDoc(doc(db,'member_central_posts','publicado')));
  }
});
test('usuário não pode se liberar, alterar publicação ou ler autorização de outro', async () => {
  const db = env.authenticatedContext('visitor').firestore();
  await assertFails(setDoc(doc(db,'member_central_access','visitor'),{allowed:true}));
  await assertFails(getDoc(doc(db,'member_central_access','member')));
  await assertFails(setDoc(doc(db,'member_central_posts','fake'),post(true,past)));
  await assertSucceeds(getDoc(doc(db,'member_central_access','visitor')));
});
test('ADM controla publicações e permissões sem tocar nos cadastros', async () => {
  const db = env.authenticatedContext('admin',{isAdmin:true}).firestore();
  await assertSucceeds(setDoc(doc(db,'member_central_access','visitor'),{allowed:true}));
  await assertFails(setDoc(doc(db,'member_central_access','pending'),{allowed:true}));
  await assertSucceeds(setDoc(doc(db,'member_central_posts','new'),post(true,past)));
  await assertFails(setDoc(doc(db,'member_central_posts','badDraft'),post(false,past)));
  await assertSucceeds(getDoc(doc(db,'member_central_posts','rascunho')));
});
