import {readFile} from 'node:fs/promises';
import {test,before,after,beforeEach} from 'node:test';
import assert from 'node:assert/strict';
import {initializeTestEnvironment,assertSucceeds,assertFails} from '@firebase/rules-unit-testing';
import {doc,getDoc,setDoc,updateDoc,deleteDoc,collection,getDocs,serverTimestamp,Timestamp,getFirestore,connectFirestoreEmulator,runTransaction,Bytes} from 'firebase/firestore';
import {initializeApp,deleteApp} from 'firebase/app';
import {getAuth,connectAuthEmulator,createUserWithEmailAndPassword,signOut} from 'firebase/auth';
let env;const projectId='demo-firststep-h07';
before(async()=>{env=await initializeTestEnvironment({projectId,firestore:{host:'127.0.0.1',port:Number(process.env.FIRESTORE_EMULATOR_HOST?.split(':').at(-1) ?? 18080),rules:await readFile(new URL('./firestore.rules',import.meta.url),'utf8')}});});
after(async()=>{await env.cleanup();});beforeEach(async()=>{await env.clearFirestore();});
const db=uid=>uid?env.authenticatedContext(uid).firestore():env.unauthenticatedContext().firestore();
const profile=(uid,extra={})=>({schemaVersion:1,uid,name:'테스트 이름',studentNumber:'00123',department:'직접 입력 예시 학과',createdAt:serverTimestamp(),updatedAt:serverTimestamp(),...extra});
test('owner only get and no cross-UID/anonymous/list/delete',async()=>{
 const a=db('fixture-a'),b=db('fixture-b'),anon=db();await assertSucceeds(setDoc(doc(a,'users/fixture-a'),profile('fixture-a')));await assertSucceeds(getDoc(doc(a,'users/fixture-a')));
 for(const other of [b,anon]){await assertFails(getDoc(doc(other,'users/fixture-a')));await assertFails(setDoc(doc(other,'users/fixture-a'),profile('fixture-a')));}
 await assertFails(getDocs(collection(a,'users')));await assertFails(setDoc(doc(a,'users/fixture-b'),profile('fixture-b')));await assertFails(deleteDoc(doc(a,'users/fixture-a')));
});
test('required exact fields/types/lengths and leading zero string',async()=>{
 const a=db('fixture-a'),ref=doc(a,'users/fixture-a');
 for(const bad of [{name:''},{name:' '},{name:' trim'},{name:'\f'},{name:'\u000BName'},{department:'Name\u001F'},{name:' trim\ninner'},{department:'inner\n '},{department:'tail '},{studentNumber:123},{schemaVersion:2},{schemaVersion:'1'},{name:'x'.repeat(81)},{studentNumber:'x'.repeat(41)},{department:'x'.repeat(121)},{admin:true},{complete:true},{uid:'fixture-b'},{createdAt:Timestamp.fromMillis(1)},{updatedAt:Timestamp.fromMillis(1)}])await assertFails(setDoc(ref,profile('fixture-a',bad)));
 const missing=profile('fixture-a');delete missing.department;await assertFails(setDoc(ref,missing));await assertSucceeds(setDoc(ref,profile('fixture-a')));assert.equal((await getDoc(ref)).data().studentNumber,'00123');
});
test('immutable ownership/creation/schema on update',async()=>{
 const a=db('fixture-a'),ref=doc(a,'users/fixture-a');await setDoc(ref,profile('fixture-a'));const created=(await getDoc(ref)).data().createdAt;
 await assertSucceeds(updateDoc(ref,{department:'수정 예시 학과',updatedAt:serverTimestamp()}));
 for(const bad of [{uid:'fixture-b'},{createdAt:serverTimestamp()},{schemaVersion:0},{role:'owner'},{name:null},{studentNumber:''}])await assertFails(updateDoc(ref,{...bad,updatedAt:serverTimestamp()}));
 assert.deepEqual((await getDoc(ref)).data().createdAt,created);
});
test('server-seeded incomplete profile can complete preserving metadata',async()=>{
 await env.withSecurityRulesDisabled(async c=>{await setDoc(doc(c.firestore(),'users/fixture-a'),{schemaVersion:1,uid:'fixture-a',createdAt:Timestamp.fromMillis(1),updatedAt:Timestamp.fromMillis(1)});});
 const a=db('fixture-a'),ref=doc(a,'users/fixture-a');await assertSucceeds(updateDoc(ref,{name:'입력 예시',studentNumber:'0001',department:'기타 예시',updatedAt:serverTimestamp()}));assert.equal((await getDoc(ref)).data().createdAt.toMillis(),1);
});
test('deny unrelated/progress/subcollections even owner',async()=>{
 const a=db('fixture-a');for(const path of ['progress/fixture-a','users/fixture-a/progress/software','photos/fixture-a','profiles/fixture-a']){await assertFails(setDoc(doc(a,path),{uid:'fixture-a'}));await assertFails(getDoc(doc(a,path)));}
});
test('actual local Auth emulator identity reaches Firestore owner rules (not Google)',async()=>{
 const app=initializeApp({projectId,apiKey:'local-emulator-only'},'rules-auth-fixture');
 try{const auth=getAuth(app);connectAuthEmulator(auth,'http://' + (process.env.FIREBASE_AUTH_EMULATOR_HOST ?? '127.0.0.1:19099'),{disableWarnings:true});
 const account=await createUserWithEmailAndPassword(auth,`fixture-${Date.now()}@example.invalid`,'local-fixture-password'),uid=account.user.uid;
 const store=getFirestore(app);connectFirestoreEmulator(store,'127.0.0.1',Number(process.env.FIRESTORE_EMULATOR_HOST?.split(':').at(-1) ?? 18080));
 await assertSucceeds(setDoc(doc(store,'users',uid),profile(uid)));await assertFails(setDoc(doc(store,'users','different-fixture-owner'),profile('different-fixture-owner')));
 await signOut(auth);await assertFails(getDoc(doc(store,'users',uid)));
 }finally{await deleteApp(app);}
});

test('supplementary characters respect UTF16 field bounds',async()=>{for(const [field,limit] of [['name',80],['studentNumber',40],['department',120]]){for(const count of [limit/2,limit/2+1]){const uid='utf16-'+field+'-'+count,ref=doc(db(uid),'users',uid);const write=setDoc(ref,profile(uid,{[field]:'😀'.repeat(count)}));if(count*2<=limit)await assertSucceeds(write);else await assertFails(write);}}});

const student = (uid, provider = 'google.com') =>
  env.authenticatedContext(uid, {firebase: {sign_in_provider:provider}}).firestore();
const history = uid => `users/${uid}/studentLearningHistory`;
const course = (extra = {}) => ({
  schemaVersion:1, tourId:'software', contentVersion:'student_tours_v1',
  score:2, total:3, completedAtMillis:1000, ...extra,
});
const software = 'software_student_tours_v1';

test('Google history requires a complete owner profile for creation and restore', async () => {
  const uid = 'history-student';
  const account = student(uid);
  const ref = doc(account, history(uid), software);
  await assertFails(getDoc(ref));
  await assertFails(getDocs(collection(account, history(uid))));
  await assertFails(setDoc(ref, course()));
  await env.withSecurityRulesDisabled(c =>
    setDoc(doc(c.firestore(), 'users', uid), {schemaVersion:1, uid}));
  await assertFails(setDoc(ref, course()));
  await env.withSecurityRulesDisabled(c => setDoc(doc(c.firestore(), 'users', uid), profile(uid)));
  assert.equal((await assertSucceeds(getDoc(ref))).exists(), false);
  await assertSucceeds(setDoc(ref, course()));
  for (const outsider of [db(), db(uid), student('other-owner')]) {
    await assertFails(getDoc(doc(outsider, history(uid), software)));
    await assertFails(getDocs(collection(outsider, history(uid))));
    await assertFails(setDoc(doc(outsider, history(uid), software), course()));
  }
  const otherDevice = student(uid);
  const restored = await assertSucceeds(getDocs(collection(otherDevice, history(uid))));
  assert.deepEqual(restored.docs.map(row => row.data()), [course()]);
});

test('history allowlist, exact schema, immutability and concurrent idempotence', async () => {
  const uid = 'history-idempotence';
  const a = student(uid), b = student(uid);
  await setDoc(doc(a, 'users', uid), profile(uid));
  const ref = doc(a, history(uid), software);
  for (const invalid of [
    {tourId:'software_demo'}, {tourId:null}, {contentVersion:'legacy'},
    {score:4}, {score:-1}, {score:1.5}, {total:4}, {completedAtMillis:0},
    {completedAtMillis:253402300800000}, {studentNumber:'0001'}, {answers:[1, 2, 3]},
  ]) await assertFails(setDoc(ref, course(invalid)));
  await assertFails(setDoc(doc(a, history(uid), 'wrong_key'), course()));
  const record = (store, score) => runTransaction(store, async transaction => {
    const target = doc(store, history(uid), software);
    const existing = await transaction.get(target);
    if (existing.exists()) return existing.data().score;
    transaction.set(target, course({score}));
    return score;
  });
  const scores = await Promise.all([record(a, 0), record(b, 3)]);
  assert.equal(scores[0], scores[1]);
  assert.equal((await getDocs(collection(a, history(uid)))).size, 1);
  await assertFails(updateDoc(ref, {score:(scores[0] + 1) % 4}));
  await assertFails(deleteDoc(ref));
  for (const tourId of ['korean','child_studies','marine_bio_resources','civil_engineering','nursing','graduate_education'])
    await assertSucceeds(setDoc(doc(a, history(uid), `${tourId}_student_tours_v1`), course({tourId})));
  assert.equal((await getDocs(collection(b, history(uid)))).size, 7);
});

test('Kakao history is isolated by UID and requires the exact configured provider', async () => {
  const uid = 'kakao-student';
  const account = student(uid, 'oidc.kakao');
  const ref = doc(account, history(uid), software);
  await assertFails(setDoc(ref, course()));
  await assertSucceeds(setDoc(doc(account, 'users', uid), profile(uid)));
  await assertSucceeds(setDoc(ref, course()));
  assert.deepEqual((await assertSucceeds(getDoc(ref))).data(), course());
  await assertFails(updateDoc(ref, {score: 3}));
  for (const other of [student('google-student'), student('other-kakao', 'oidc.kakao'),
      student(uid, 'oidc.other'), student(uid, 'anonymous')]) {
    await assertFails(getDocs(collection(other, history(uid))));
    await assertFails(getDoc(doc(other, history(uid), software)));
    await assertFails(setDoc(doc(other, history(uid), software), course()));
  }
});

const visitPath = uid => `users/${uid}/fieldVisits/software-office`;
const visit = (extra = {}) => ({schemaVersion:1, visitedAtMillis:1000, ...extra});

test('office visit requires a complete profile and exact provider, with owner-only fixed-document access', async () => {
  const uid = 'visit-owner', account = student(uid), ref = doc(account, visitPath(uid));
  await assertFails(getDoc(ref));
  await assertFails(setDoc(ref, visit()));
  await env.withSecurityRulesDisabled(c => setDoc(doc(c.firestore(), 'users', uid), {schemaVersion:1, uid}));
  await assertFails(getDoc(ref));
  await assertFails(setDoc(ref, visit()));
  await env.withSecurityRulesDisabled(c => setDoc(doc(c.firestore(), 'users', uid), profile(uid)));
  assert.equal((await assertSucceeds(getDoc(ref))).exists(), false);
  await assertSucceeds(setDoc(ref, visit()));
  for (const other of [db(), db(uid), student('another-owner'), student(uid, 'anonymous'), student(uid, 'oidc.other')]) {
    await assertFails(getDoc(doc(other, visitPath(uid))));
    await assertFails(setDoc(doc(other, visitPath(uid)), visit({visitedAtMillis:900})));
  }
  await assertFails(getDocs(collection(account, `users/${uid}/fieldVisits`)));
  await assertFails(getDoc(doc(account, `users/${uid}/fieldVisits/other-office`)));
  await assertFails(setDoc(doc(account, `users/${uid}/fieldVisits/other-office`), visit()));
  await assertFails(deleteDoc(ref));
  assert.deepEqual((await assertSucceeds(getDoc(doc(student(uid, 'oidc.kakao'), visitPath(uid))))).data(), visit());
});

test('office visit validates exact schema and only accepts an earlier valid time', async () => {
  const uid = 'visit-validation', account = student(uid, 'oidc.kakao');
  await setDoc(doc(account, 'users', uid), profile(uid));
  const ref = doc(account, visitPath(uid));
  for (const invalid of [
    {schemaVersion:2}, {schemaVersion:'1'}, {visitedAtMillis:0}, {visitedAtMillis:-1},
    {visitedAtMillis:1.5}, {visitedAtMillis:'1000'}, {visitedAtMillis:253402300800000},
    {answers:[1]}, {uid},
  ]) await assertFails(setDoc(ref, visit(invalid)));
  await assertFails(setDoc(ref, {schemaVersion:1}));
  await assertFails(setDoc(ref, {visitedAtMillis:1000}));
  await assertSucceeds(setDoc(ref, visit({visitedAtMillis:253402300799999})));
  await assertSucceeds(updateDoc(ref, {visitedAtMillis:1000}));
  for (const invalid of [
    {visitedAtMillis:1000}, {visitedAtMillis:1001}, {visitedAtMillis:0},
    {visitedAtMillis:1.5}, {schemaVersion:2, visitedAtMillis:999},
    {visitedAtMillis:999, extra:true},
  ]) await assertFails(updateDoc(ref, invalid));
  await assertSucceeds(setDoc(ref, visit({visitedAtMillis:1})));
  assert.deepEqual((await getDoc(ref)).data(), visit({visitedAtMillis:1}));
  await assertFails(deleteDoc(ref));
});


test('avatar permits only the owner Google or Kakao fixed document, including delete', async () => {
  const uid = 'avatar-owner';
  const path = `users/${uid}/privateProfile/avatar`;
  for (const provider of ['google.com', 'oidc.kakao']) {
    const account = student(uid, provider), ref = doc(account, path);
    assert.equal((await assertSucceeds(getDoc(ref))).exists(), false);
    await assertSucceeds(setDoc(ref, {jpeg:Bytes.fromUint8Array(new Uint8Array([1]))}));
    await assertSucceeds(updateDoc(ref, {jpeg:Bytes.fromUint8Array(new Uint8Array(65536))}));
    assert.equal((await assertSucceeds(getDoc(ref))).data().jpeg.toUint8Array().length, 65536);
    for (const other of [db(), db(uid), student('another-owner'), student('another-kakao', 'oidc.kakao'),
      student(uid, 'anonymous'), student(uid, 'password'), student(uid, 'oidc.other')]) {
      const target = doc(other, path);
      await assertFails(getDoc(target));
      await assertFails(setDoc(target, {jpeg:Bytes.fromUint8Array(new Uint8Array([1]))}));
      await assertFails(updateDoc(target, {jpeg:Bytes.fromUint8Array(new Uint8Array([1]))}));
      await assertFails(deleteDoc(target));
    }
    await assertFails(getDocs(collection(account, `users/${uid}/privateProfile`)));
    await assertFails(getDoc(doc(account, `users/${uid}/privateProfile/other`)));
    await assertFails(setDoc(doc(account, `users/${uid}/privateProfile/other`), {jpeg:Bytes.fromUint8Array(new Uint8Array([1]))}));
    await assertSucceeds(deleteDoc(ref));
  }
});

test('avatar validates exact bytes field on create and update', async () => {
  const uid = 'avatar-validation', account = student(uid), ref = doc(account, `users/${uid}/privateProfile/avatar`);
  const valid = {jpeg:Bytes.fromUint8Array(new Uint8Array([1]))};
  const invalid = [{}, {jpeg:null}, {jpeg:'abc'}, {jpeg:[1]},
    {jpeg:Bytes.fromUint8Array(new Uint8Array())},
    {jpeg:Bytes.fromUint8Array(new Uint8Array(65537))}, {...valid, extra:true}];
  for (const value of invalid) await assertFails(setDoc(ref, value));
  await assertSucceeds(setDoc(ref, valid));
  for (const value of invalid) await assertFails(setDoc(ref, value));
  await assertFails(updateDoc(ref, {extra:true}));
  await assertSucceeds(deleteDoc(ref));
});

const timetablePath = uid => `users/${uid}/timetable2026Fall`;

test('timetable selections and removal tombstones restore across devices before social users complete their profile', async () => {
  for (const provider of ['google.com', 'oidc.kakao']) {
    const uid = 'schedule-' + provider, account = student(uid, provider);
    const path = timetablePath(uid), section = doc(account, path, '12');
    assert.equal((await getDoc(doc(account, 'users', uid))).exists(), false);
    assert.equal((await assertSucceeds(getDocs(collection(account, path)))).size, 0);
    await assertSucceeds(setDoc(section, {selected:true}));
    const peer = student(uid, provider);
    assert.equal((await assertSucceeds(getDoc(doc(peer, path, '12')))).data().selected, true);
    await assertSucceeds(updateDoc(doc(peer, path, '12'), {selected:false}));
    assert.deepEqual((await assertSucceeds(getDocs(collection(account, path)))).docs.map(d => d.data()), [{selected:false}]);
    await assertFails(deleteDoc(section));
    await assertSucceeds(setDoc(doc(peer, path, '25'), {selected:false}));
    await assertSucceeds(updateDoc(section, {selected:true}));
  }
});

test('timetable documents validate exact schema and reject malformed IDs and other users', async () => {
  const uid = 'schedule-owner', account = student(uid), path = timetablePath(uid);
  await setDoc(doc(account, 'users', uid), profile(uid));
  for (const id of ['0', '-1', '01', '1.5', '1a']) {
    const ref = doc(account, path, id);
    await assertFails(getDoc(ref));
    await assertFails(setDoc(ref, {selected:true}));
  }
  const section = doc(account, path, '1');
  for (const data of [{}, {selected:null}, {selected:'true'}, {selected:1}, {selected:true, uid}])
    await assertFails(setDoc(section, data));
  await assertSucceeds(setDoc(section, {selected:true}));
  await assertFails(updateDoc(section, {extra:false}));
  await assertFails(setDoc(doc(account, `users/${uid}/timetable2027Spring/1`), {selected:true}));
  for (const outsider of [db(), student('schedule-other'), student(uid, 'anonymous'), student(uid, 'password')]) {
    await assertFails(getDoc(doc(outsider, path, '1')));
    await assertFails(getDocs(collection(outsider, path)));
    await assertFails(setDoc(doc(outsider, path, '1'), {selected:false}));
    await assertFails(deleteDoc(doc(outsider, path, '1')));
  }
});

test('reserved guest and anonymous UIDs cannot use the timetable even with a social provider claim', async () => {
  for (const uid of ['Guest', 'anonymous']) {
    const account = student(uid), path = timetablePath(uid);
    await assertFails(getDoc(doc(account, path, '12')));
    await assertFails(getDocs(collection(account, path)));
    await assertFails(setDoc(doc(account, path, '12'), {selected:true}));
  }
});

for (const courseId of ['central-library-v1', 'hwangryong-library-v1']) {
  test(`${courseId} restores only for its signed-in owner and cannot regress`, async () => {
    const uid = 'library-owner', account = student(uid);
    const path = ['users', uid, 'campusJourneys', courseId];
    const row = (step, completedAtMillis = 0) => ({schemaVersion: 1, step, completedAtMillis});
    const ref = doc(account, ...path);
    await assertFails(getDoc(ref));
    await assertSucceeds(setDoc(doc(account, 'users', uid), profile(uid)));
    await assertSucceeds(setDoc(ref, row(1)));
    await assertSucceeds(setDoc(ref, row(2)));
    assert.deepEqual((await assertSucceeds(getDoc(doc(student(uid), ...path)))).data(), row(2));
    await assertFails(setDoc(ref, row(1)));
    for (const bad of [row(0), row(4), row(2, 50), row(3), {...row(3, 42), gpsVerified: true}])
      await assertFails(setDoc(ref, bad));
    await assertSucceeds(setDoc(ref, row(3, 500)));
    await assertFails(setDoc(ref, row(3, 501)));
    await assertSucceeds(setDoc(ref, row(3, 450)));
    assert.deepEqual((await assertSucceeds(getDoc(doc(student(uid, 'oidc.kakao'), ...path)))).data(), row(3, 450));
    for (const denied of [db(), student('another-student'), student(uid, 'anonymous')]) {
      await assertFails(getDoc(doc(denied, ...path)));
      await assertFails(setDoc(doc(denied, ...path), row(3, 440)));
    }
    const other = courseId === 'central-library-v1' ? 'hwangryong-library-v1' : 'central-library-v1';
    assert.equal((await assertSucceeds(getDoc(doc(account, 'users', uid, 'campusJourneys', other)))).exists(), false);
    await assertFails(getDocs(collection(account, 'users', uid, 'campusJourneys')));
    await assertFails(deleteDoc(ref));
    await assertFails(setDoc(doc(account, 'users', uid, 'campusJourneys', 'unapproved'), row(1)));
  });
}

test('tour reset cutoffs are admin-written, owner-readable and fence only old tour completions', async () => {
  const uid = 'reset-owner', account = student(uid), cutoff = 700;
  const marker = 'users/' + uid + '/tourResets/current';
  const library = 'users/' + uid + '/campusJourneys/central-library-v1';
  const hwangryong = 'users/' + uid + '/campusJourneys/hwangryong-library-v1';
  const libraryRow = (step, completedAtMillis = 0) => ({schemaVersion: 1, step, completedAtMillis});
  await setDoc(doc(account, 'users', uid), profile(uid));
  await assertFails(setDoc(doc(account, marker), {cutoffMillis: cutoff}));
  await env.withSecurityRulesDisabled(c => setDoc(doc(c.firestore(), marker), {cutoffMillis: cutoff}));
  assert.equal((await assertSucceeds(getDoc(doc(account, marker)))).get('cutoffMillis'), cutoff);
  await assertFails(getDoc(doc(student('different-owner'), marker)));
  await assertFails(getDoc(doc(db(), marker)));
  await assertFails(getDocs(collection(account, 'users/' + uid + '/tourResets')));
  await assertFails(updateDoc(doc(account, marker), {cutoffMillis: 1}));
  await assertFails(deleteDoc(doc(account, marker)));
  for (const stale of [cutoff - 1, cutoff]) {
    await assertFails(setDoc(doc(account, visitPath(uid)), visit({visitedAtMillis: stale})));
    await assertFails(setDoc(doc(account, library), libraryRow(3, stale)));
    await assertFails(setDoc(doc(account, hwangryong), libraryRow(3, stale)));
  }
  await assertSucceeds(setDoc(doc(account, hwangryong), libraryRow(3, cutoff + 1)));
  await assertSucceeds(setDoc(doc(account, library), libraryRow(1)));
  await assertSucceeds(setDoc(doc(account, library), libraryRow(3, cutoff + 1)));
  await assertSucceeds(setDoc(doc(account, visitPath(uid)), visit({visitedAtMillis: cutoff + 1})));
  await assertFails(updateDoc(doc(account, visitPath(uid)), {visitedAtMillis: cutoff}));
  await assertFails(updateDoc(doc(account, library), {completedAtMillis: cutoff}));
  await assertSucceeds(setDoc(doc(account, history(uid), software), course()));
  const other = student('reset-control');
  await setDoc(doc(other, 'users/reset-control'), profile('reset-control'));
  await assertSucceeds(setDoc(doc(other, visitPath('reset-control')), visit({visitedAtMillis: cutoff})));
});
