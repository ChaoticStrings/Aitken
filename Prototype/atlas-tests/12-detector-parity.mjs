// Detector parity, Prototype side (cleanup slice S1, docs/verification/CLEANUP_S1.md).
// Runs Review's DSP MIRROR on the real trimmed ride and compares it with the golden file the
// Kotlin reference writes (app/src/test/java/com/aitken/recording/DetectorParityTest.kt).
// Timings must match to the nanosecond; amplitudes to 1e-5 relative, because Kotlin computes in
// 32-bit floats and the page in doubles (measured gap on this ride: about 2e-7).
import fs from 'fs'; import path from 'path';
import { serve, ROOT } from './harness.mjs';
import { LOG, checker, fresh, Z, finish } from './helpers.mjs';
const log=LOG(), c=checker(log); await serve(8765);
setTimeout(()=>{log('HARD TIMEOUT');process.exit(2)},120000);
const golden=JSON.parse(fs.readFileSync(path.join(ROOT,'..','..','fixtures','session_trimmed_90s','expected','detector.json'),'utf8'));
const REL=1e-5, close=(a,b)=>Math.abs(a-b)<=REL*Math.max(1,Math.abs(b));

const {ctx,page,errs}=await fresh();
const ev=(fn,a)=>page.evaluate(fn,a);
await page.setInputFiles('#fileInput',Z+'session_20260913_095700_v11.zip');
await page.waitForFunction(()=>AitkenWB.debug.S.loaded);

log('# defaults');
// The page keeps config.json's names; the golden file uses the Kotlin parameter names.
const NAMES={calibrationDurationMs:'calibrationDurationMs',peakFactor:'stdFactor',roughFactor:'roughSensitivity',floor:'floorStd',
  rollingWindowMs:'rollingWindowMs',endQuietMs:'endQuietMs',minSegmentDurationMs:'minSegmentDurationMs',turnYawThresholdRadS:'turnYawThresholdRadS'};
const defaults=await ev(()=>({...AitkenWB.debug.DEFAULT_DETECTION_TUNABLES}));
for(const [k,pk] of Object.entries(NAMES)) c(`default ${pk} equals Kotlin's ${k}`,defaults[pk]===golden.parameters[k],{page:defaults[pk],kotlin:golden.parameters[k]});

log('\n# vertical signal');
// recomputeVertical mirrors GravityEstimator + Verticalizer. The phone computed from unrounded
// accelerometer readings and wrote both those readings and its result rounded to 3 decimals, so
// the recomputation sees slightly different inputs: up to 0.0005 from the output rounding plus
// about 0.0009 (0.0005 x sqrt 3) from the inputs. Measured on this ride: 0.000585 m/s^2.
const vgap=await ev(()=>{const S=AitkenWB.debug.S, v=AitkenWB.debug.recomputeVertical(S.sensor); let m=0; for(let i=0;i<v.length;i++) m=Math.max(m,Math.abs(v[i]-S.sensor.vertical[i])); return m;});
c('recomputed vertical matches the on-device column within CSV rounding',vgap<=0.0015,vgap);

log('\n# calibration and segments against the Kotlin golden file');
const sim=await ev(()=>{const D=AitkenWB.debug, S=D.S;
  const r=D.simulateDetector(D.recomputeVertical(S.sensor), S.sensor.tNs, S.sensor.gz, S.gps, D.DEFAULT_DETECTION_TUNABLES);
  return {calib:r.calib, segs:r.segs.map(s=>({startNs:s.startNs,durationNs:s.durationNs,peakM:s.peakM,rmsM:s.rmsM}))};});
const g=golden.calibration;
c('calibration finished',!!sim.calib);
for(const k of ['peakCount','cleanMs','elapsedMs','windowFilled']) c(`calibration ${k} is identical`,sim.calib[k]===g[k],{page:sim.calib[k],kotlin:g[k]});
for(const k of ['mThreshold','dThreshold','meanPeak','maxRoughness']) c(`calibration ${k} agrees`,close(sim.calib[k],g[k]),{page:sim.calib[k],kotlin:g[k]});
c('same number of segments',sim.segs.length===golden.segments.length,{page:sim.segs.length,kotlin:golden.segments.length});
golden.segments.forEach((e,i)=>{ const s=sim.segs[i]||{};
  c(`segment ${i}: start and duration identical to the nanosecond`,s.startNs===e.startNs&&s.durationNs===e.durationNs,{page:[s.startNs,s.durationNs],kotlin:[e.startNs,e.durationNs]});
  c(`segment ${i}: peak_m and rms_m agree`,close(s.peakM,e.peakM)&&close(s.rmsM,e.rmsM),{page:[s.peakM,s.rmsM],kotlin:[e.peakM,e.rmsM]});
});

log('\n# the Review panel shows the same result');
await page.click('#btnTunables'); await page.click('#btnResetDetection');
await page.check('#chkSimulate'); await page.waitForTimeout(200);
const summary=await ev(()=>document.getElementById('simSummary').textContent);
c('Simulate reports the golden segment count',summary.includes('Simulated: '+golden.segments.length),summary);
c('Simulate reports the golden M threshold',summary.includes('sim M '+g.mThreshold.toFixed(2)),summary);
c('no console errors',errs.length===0,errs);
await ctx.close(); process.exit(await finish(c));
