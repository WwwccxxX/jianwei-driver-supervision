// Node 24. No package installation, camera, network, database or real accounts.
// Run: node tests/client.mjs
import { readFileSync } from 'node:fs';
import { stripTypeScriptTypes } from 'node:module';
import { runInNewContext } from 'node:vm';
import { strict as assert } from 'node:assert';

const read = path => readFileSync(new URL('../src/' + path, import.meta.url), 'utf8');
const vue = name => read('views/' + name + '.vue').split('<script setup lang="ts">')[1].split('</script>')[0];
const between = (s, start, end) => {
  const i = s.indexOf(start), j = s.indexOf(end, i+1);
  assert.ok(i >= 0 && j > i, 'expected source markers ' + start + ', ' + end);
  return s.slice(i, j);
};
const run = (source, dependencies, exports) => {
  const js = stripTypeScriptTypes(source.replace(/^import [^;]+;/gm, '').replace(/^export /gm, ''));
  return runInNewContext(js + '\n;({ ' + exports + ' })', dependencies);
};
const asRef = value => ({value});
const deferred = () => {
  let resolve;
  const promise = new Promise(done => { resolve = done; });
  return {promise, resolve};
};
const flush = async () => { for (let n=0; n<12; n++) await Promise.resolve(); };
let count = 0;
async function check(label, body) {
  await body();
  console.log('PASS ' + ++count + ' ' + label);
}

const calls = [], popups = [];
let apiCode = 200;
const api = {
  async post(path, body, config) {
    calls.push({path, body, config});
    return {data:{code:apiCode, data:null, message:'blocked'}};
  },
  async get(path, config) {
    calls.push({path, config});
    return {data:{code:apiCode, data:null}};
  },
};
const {submitViolationAppeal,reviewViolationAppeal} = run(read('api/violation.ts'), {api}, 'submitViolationAppeal,reviewViolationAppeal');
const pending = {id:'VIO-704', appealId:13, status:'pending_cancellation'};
const ui = {
  ref:asRef, selectedAppeal:asRef(pending), rejectionReason:asRef(' reviewed '),
  filteredEvents:asRef([pending,{id:'VIO-705',appealId:18,status:'pending_cancellation'}]),
  showAppealDetail:asRef(true),showRejectReasonModal:asRef(true),
  loadViolations:async()=>{},loadStats:async()=>{},
  reviewViolationAppeal,window:{alert:text=>popups.push(text)},
};
const manage = vue('admin/ViolationsManagement');
const actions = run(
  between(manage,'const reviewing =', 'const openAppealDetail =') +
  between(manage,'const handleRejectAppeal =','const getLevelColor ='),
  ui, 'approveCancellation,batchApproveClaims,handleRejectAppeal'
);
await check('submit uses violation 704; approval, rejection and visible batch use appeal 13/18',async()=>{
  await submitViolationAppeal('VIO-704','reason');
  await actions.approveCancellation(pending);
  ui.rejectionReason.value = ' reviewed ';
  await actions.handleRejectAppeal();
  await actions.batchApproveClaims();
  assert.deepEqual(calls.map(x=>[x.path,x.body.status,x.body.reason]),[
    ['/api/driver/violations/704/appeal',undefined,'reason'],
    ['/api/admin/violations/13/appeal/review',1,'管理员审核通过'],
    ['/api/admin/violations/13/appeal/review',2,'reviewed'],
    ['/api/admin/violations/13/appeal/review',1,'批量审核通过'],
    ['/api/admin/violations/18/appeal/review',1,'批量审核通过'],
  ]);
  const view = read('views/admin/ViolationsManagement.vue');
  assert.match(view, /@click="approveCancellation\(evt\)"/);
  assert.match(view, /@click="approveCancellation\(selectedAppeal\)"/);
});
await check('missing and invalid appeal IDs never produce a review request',async()=>{
  calls.length = 0;
  for (const appealId of [null,undefined,0,-7,'VIO-704',1.2]) await actions.approveCancellation({...pending,appealId});
  await actions.approveCancellation({...pending,status:'active'});
  assert.equal(calls.length,0);
  assert.equal(popups.length,7);
});
await check('business errors do not announce success or close the review panel',async()=>{
  apiCode = 409;
  ui.showAppealDetail.value = true;
  await actions.approveCancellation(pending);
  assert.equal(popups.at(-1),'blocked');
  assert.equal(ui.showAppealDetail.value,true);
  await assert.rejects(submitViolationAppeal('VIO-704','retry'),/blocked/);
  apiCode = 200;
});
await check('repeated approval click while request is pending sends once',async()=>{
  calls.length = 0;
  await Promise.all([actions.approveCancellation(pending),actions.approveCancellation(pending)]);
  assert.equal(calls.length,1);
});
await check('Axios adapters forward AbortSignal for heartbeat, inference, ingest and poll',async()=>{
  calls.length=0;
  const realtime = run(read('api/realtime-monitor.ts'), {api}, 'heartbeatRealtimeSession,inferRealtimeFrame,ingestAlgorithmEvent,fetchDriverCurrentMonitor');
  const {signal} = new AbortController();
  await realtime.heartbeatRealtimeSession({},signal);
  await realtime.inferRealtimeFrame({},signal);
  await realtime.ingestAlgorithmEvent({},signal);
  await realtime.fetchDriverCurrentMonitor(signal);
  assert.equal(calls.length,4);
  assert.ok(calls.every(x=>x.config.signal === signal));
});

function createMonitor() {
  const writes = [], frames = [], speech = [], intervals = new Map(), alerts=[];
  let seq=0, now=0;
  const browser = {
    setInterval(cb,ms) { intervals.set(++seq,{cb,ms}); return seq; },
    clearInterval(id){ intervals.delete(id); },
    setTimeout(){return ++seq;},clearTimeout(){},
    speechSynthesis:{speak:msg=>{ if(msg.text) speech.push(msg.text); }, cancel(){}},
    alert:text=>alerts.push(text),
  };
  const control = {
    infer: async()=>({normalizedEvents:[]}),
    ingest: async()=>({}),
    state: async()=>({tripStatus:'running',safetyScore:0,violations:[]}),
    restore: async()=>null,
    getMedia: async()=>({getTracks:()=>[]}),
  };
  let mount;
  const deps = {
    ref:asRef, AbortController, window:browser, Date:class extends Date{static now(){return now;}},
    onMounted:fn=>{mount=fn;},onBeforeUnmount:()=>{},nextTick:async()=>{},
    SpeechSynthesisUtterance:class { constructor(text){this.text=text;} },
    navigator:{mediaDevices:{getUserMedia:()=>control.getMedia()}},
    inferRealtimeFrame:(payload,signal)=>{frames.push({payload,signal}); return control.infer();},
    ingestAlgorithmEvent:(payload,signal)=>{writes.push({payload,signal}); return control.ingest();},
    heartbeatRealtimeSession: async()=>({}),
    getCurrentRealtimeSession:()=>control.restore(),
    fetchDriverCurrentMonitor:()=>control.state(),
    startRealtimeSession:async()=>({sessionId:'launch'}),
    stopRealtimeSession:async()=>{},
  };
  const h = run(vue('h5/H5Monitor'),deps,'videoRef,captureCanvasRef,monitor,beginRun,captureAndInfer,startInferenceLoop,stopCamera,startCamera,syncMonitorState,showAlertModal,realtimeStatus,running,sessionId,stopping');
  h.videoRef.value={readyState:2,videoWidth:640,videoHeight:480,pause(){},play:async()=>{},setAttribute(){}};
  h.captureCanvasRef.value={getContext:()=>({drawImage(){}}),toDataURL:()=>'data:image/jpeg;base64,image'};
  return {...h,control,writes,frames,speech,intervals,alerts,mount,tick:n=>{now+=n;}};
}
const event = {eventCode:'phone_use',confidence:0,rawLabel:'使用手机',dangerLevel:2};
const result = {normalizedEvents:[event]};

await check('1.5 s timer gives 40 sampling opportunities over 60 s with immediate responses',async()=>{
  const h=createMonitor();
  await h.startCamera();
  assert.deepEqual([...h.intervals.values()].map(x=>x.ms).sort((a,b)=>a-b),[1500,4000,10000,60000]);
  const {cb}=[...h.intervals.values()].find(x=>x.ms===1500);
  for (let i=0;i<40;i++) { h.tick(1500); cb(); await flush(); }
  assert.equal(h.frames.length,40);
  assert.ok(h.frames.every((f,i)=>f.payload.timestamp===1500*(i+1)));
  await h.stopCamera();
  assert.equal(h.intervals.size,0);
  cb(); await flush();
  assert.equal(h.frames.length,40);
});
await check('zero confidence is transmitted as zero and zero score survives a new alert',async()=>{
  const h=createMonitor(), a=h.beginRun({sessionId:'a'});
  await h.syncMonitorState(a);
  assert.equal(h.monitor.value.safetyScore,0);
  h.control.infer=async()=>result;
  await h.captureAndInfer(a);
  assert.equal(h.writes[0].payload.confidence,0);
  assert.equal(h.monitor.value.safetyScore,0);
  assert.equal(h.speech.length,1);
  h.control.state=async()=>({tripStatus:'running',safetyScore:100,violations:[]});
  await h.syncMonitorState(a);
  assert.equal(h.monitor.value.safetyScore,100);
  assert.match(read('views/h5/H5Monitor.vue'),/monitor.safetyScore \?\? '--'/);
});
await check('inference failure and disabled replies create no simulated writes, speech or popups; next sample recovers',async()=>{
  const h=createMonitor(), a=h.beginRun({sessionId:'a'});
  h.control.infer=async()=>{throw Error('offline');};
  for (let i=0;i<20;i++) await h.captureAndInfer(a);
  h.control.infer=async()=>({message:'inference-service disabled'});
  await h.captureAndInfer(a);
  assert.equal(h.writes.length,0);
  assert.equal(h.speech.length,0);
  assert.equal(h.showAlertModal.value,false);
  assert.match(h.realtimeStatus.value,/重试/);
  h.control.infer=async()=>({normalizedEvents:[]});
  await h.captureAndInfer(a);
  assert.equal(h.realtimeStatus.value,'实时推理进行中');
});
await check('slow inference and slow writes both block overlapping samples',async()=>{
  const h=createMonitor(), a=h.beginRun({sessionId:'a'}), inf=deferred(), db=deferred();
  h.control.infer=()=>inf.promise;
  h.control.ingest=()=>db.promise;
  const first=h.captureAndInfer(a);
  await h.captureAndInfer(a);
  assert.equal(h.frames.length,1);
  inf.resolve(result); await flush();
  await h.captureAndInfer(a);
  assert.equal(h.frames.length,1);
  assert.equal(h.writes.length,1);
  db.resolve({}); await first;
  await h.captureAndInfer(a);
  assert.equal(h.frames.length,2);
});
await check('stop aborts old signal, ignores stale frame and cannot unlock a new run with the same ID',async()=>{
  const h=createMonitor(), a=h.beginRun({sessionId:'reuse'}), old=deferred(), fresh=deferred();
  h.control.infer=()=>old.promise;
  const first=h.captureAndInfer(a);
  await h.stopCamera(); await flush();
  assert.equal(h.frames[0].signal.aborted,true);
  const b=h.beginRun({sessionId:'reuse'});
  h.control.infer=()=>fresh.promise;
  const next=h.captureAndInfer(b);
  old.resolve(result); await first;
  await h.captureAndInfer(b);
  assert.equal(h.frames.length,2);
  assert.equal(h.writes.length,0);
  fresh.resolve(result); await next;
  assert.equal(h.writes.length,1);
  assert.equal(h.writes[0].signal,b.controller.signal);
  assert.equal(h.speech.length,1);
});
await check('late event write and monitor poll do not alter another session',async()=>{
  const h=createMonitor(), a=h.beginRun({sessionId:'old'}), db=deferred(), state=deferred();
  h.control.infer=async()=>result;
  h.control.ingest=()=>db.promise;
  h.control.state=()=>state.promise;
  const first=h.captureAndInfer(a), poll=h.syncMonitorState(a);
  await flush();
  assert.equal(h.writes[0].payload.sessionId,'old');
  await h.stopCamera(); await flush();
  h.beginRun({sessionId:'new'});
  db.resolve({});
  state.resolve({tripStatus:'running',safetyScore:1,currentAlert:{id:'old',voiceText:'test'}});
  await Promise.all([first,poll]);
  assert.equal(h.sessionId.value,'new');
  assert.equal(h.monitor.value.safetyScore,null);
  assert.equal(h.speech.length,0);
  assert.equal(h.showAlertModal.value,false);
});
await check('warmup filters four fatigue codes before upload and presentation; later admits them',async()=>{
  const h=createMonitor(), a=h.beginRun({sessionId:'a'});
  h.control.infer=async()=>({normalizedEvents:['perclos_high','blink_frequent','yawn_frequent','head_pose_sustained'].map(eventCode=>({eventCode}))});
  await h.captureAndInfer(a);
  assert.equal(h.writes.length,0); assert.equal(h.speech.length,0);
  h.monitor.value.durationMinutes=1;
  await h.captureAndInfer(a);
  assert.equal(h.writes.length,4); assert.equal(h.speech.length,1);
});
await check('unchanged latest violation does not re-announce after the 20 s cooldown',async()=>{
  const h=createMonitor(), a=h.beginRun({sessionId:'a'});
  h.control.infer=async()=>result;
  h.control.state=async()=>({tripStatus:'running',currentAlert:{id:'42',eventCode:'phone_use',voiceText:'test'},violations:[]});
  await h.captureAndInfer(a); await h.syncMonitorState(a);
  h.tick(21000); await h.syncMonitorState(a);
  assert.equal(h.speech.length,1);
  h.control.state=async()=>({tripStatus:'running',currentAlert:{id:'43',eventCode:'phone_use',voiceText:'test2'},violations:[]});
  await h.syncMonitorState(a);
  assert.equal(h.speech.length,2);
});
await check('late camera grant and restore response cannot restart after stop',async()=>{
  const h=createMonitor(), permission=deferred(), restored=deferred();
  let stopped=false;
  h.control.getMedia=()=>permission.promise;
  h.control.restore=()=>restored.promise;
  const mount=h.mount(), start=h.startCamera();
  await h.stopCamera(); await flush();
  permission.resolve({getTracks:()=>[{stop:()=>{stopped=true;}}]});
  restored.resolve({sessionId:'stale'});
  await Promise.all([mount,start]);
  assert.equal(stopped,true);
  assert.equal(h.intervals.size,0);
  assert.equal(h.running.value,false);
  assert.equal(h.sessionId.value,'');
});
await check('zero in PC monitor, playback and archived report stays zero',()=>{
  const monitoring=run(between(vue('admin/IndividualMonitor'),'const toDriverStatus =','const drivers ='),{buildAvatar:()=>''},'mapSessionToDriver');
  const record=monitoring.mapSessionToDriver({score:0});
  assert.equal(record.score,0); assert.equal(record.status,'severe');
  const history=run(between(vue('shared/HistoryPlayback'),'const mapTripToRecord =','const records ='),{currentDriverName:asRef(''),formatDuration:()=>'',fallbackThumbnail:''},'mapTripToRecord');
  assert.equal(history.mapTripToRecord({avgScore:0,score:100}).avgScore,0);
  const reports=run(between(vue('shared/SecurityReports'),'const mapArchiveItem =','const openArchiveDetail ='),{formatReportMonthLabel:()=>'',formatViewedTime:()=>''},'mapArchiveItem');
  const item=reports.mapArchiveItem({driverName:'test',avgSessionScore:0});
  assert.equal(item.score,0); assert.equal(item.level,'高风险');
});
await check('driver draft is enabled; account toggle waits for its server update',async()=>{
  const source=vue('admin/DriverProfiles');
  assert.equal(source.match(/const toggleStatus =/g).length,1);
  const patch=deferred(), requests=[];
  const state={crypto:globalThis.crypto,drivers:asRef([]),newDriverDraftId:asRef(null),selectedDriverId:asRef(null),
    isAdding:asRef(false),editForm:asRef({}),showDetail:asRef(false),activeTab:asRef(''),defaultDocs:[],
    updateDriverStatus:async(id,enabled)=>{ requests.push([id,enabled]); await patch.promise; },
    toStatus:()=> 'active',nextTick:async()=>{},
  };
  const profile=run(between(source,'const startAdding =','const saveDriver =')+
    between(source,'const toggleStatus =','const initSafetyChart ='),state,'startAdding,toggleStatus');
  profile.startAdding();
  assert.equal(state.drivers.value[0].enabled,true);
  state.drivers.value=[{id:'9',enabled:true,isOnline:true}];
  const action=profile.toggleStatus('9');
  assert.equal(state.drivers.value[0].enabled,true);
  patch.resolve(); await action;
  assert.deepEqual(requests,[[9,false]]);
  assert.equal(state.drivers.value[0].enabled,false);
  assert.equal(state.drivers.value[0].isOnline,false);
});
await check('report batch recomputes the previous month on March 31, April 1 and January 1 without reloading and tallies failures',async()=>{
  const source=vue('shared/SecurityReports');
  const requests=[],messages=[],refresh=[];
  let calendar = [2026,2,31];
  const deps={
    computed:fn=>asRef(fn()),Date:class extends Date{constructor(){super(...calendar);}},
    isPublishingMonthlyReports:asRef(false),selectedModel:asRef('test'),selectedDriverInArchive:asRef(null),
    fetchAllDriversForPublish:async()=>[{id:3},{id:4},{id:5}],
    publishSingleReport:async(id,month)=>{requests.push([id,month]);if(id===4)throw Error('unavailable');},
    loadArchives:async()=>refresh.push('archive'),loadOverview:async()=>refresh.push('overview'),
    console:{error(){}},alert:message=>messages.push(message),
  };
  const reports=run(between(source,'const currentReportMonth =','const currentMonthReportCount =')+
    between(source,'const publishMonthlyReports =','const loadFleetReport ='),deps,'publishMonthlyReports');
  await reports.publishMonthlyReports();
  assert.deepEqual(requests,[[3,'2026.02'],[4,'2026.02'],[5,'2026.02']]);
  assert.deepEqual(refresh,['archive','overview']);
  assert.match(messages.at(-1),/成功 2 份，失败 1 份/);
  assert.equal(deps.isPublishingMonthlyReports.value,false);
  calendar=[2026,3,1];
  await reports.publishMonthlyReports();
  assert.deepEqual(requests.slice(-3),[[3,'2026.03'],[4,'2026.03'],[5,'2026.03']]);
  calendar=[2027,0,1];
  await reports.publishMonthlyReports();
  assert.deepEqual(requests.slice(-3),[[3,'2026.12'],[4,'2026.12'],[5,'2026.12']]);
  deps.fetchAllDriversForPublish=async()=>{throw Error('offline');};
  await reports.publishMonthlyReports();
  assert.match(messages.at(-1),/启动失败/);
  assert.equal(deps.isPublishingMonthlyReports.value,false);
});
await check('account status PATCH rejects a business error inside a successful HTTP response',async()=>{
  const deps={api:{patch:async(path,payload)=>{
    assert.equal(path,'/api/admin/drivers/9/status');
    assert.equal(payload.enabled,false);
    return {data:{code:403,message:'not allowed'}};
  }}};
  const {updateDriverStatus}=run(between(read('api/driver.ts'),'export async function updateDriverStatus','export async function deleteDriver'),deps,'updateDriverStatus');
  await assert.rejects(updateDriverStatus(9,false),/not allowed/);
  deps.api.patch=async()=>({data:{code:200}});
  await updateDriverStatus(9,false);
});
console.log('All ' + count + ' offline checks passed (mock HTTP, camera, timers and speech).');
