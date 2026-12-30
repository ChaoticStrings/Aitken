"""Detector parity, Python side (cleanup slice S1, docs/verification/CLEANUP_S1.md).

Compares detector_v2_replay.replay() on the shared real-ride fixture with the golden file that
the Kotlin reference writes (app/src/test/java/com/aitken/recording/DetectorParityTest.kt).

What must match exactly: the parameters, every count, and every timestamp and duration in
nanoseconds. A sample either breaches the threshold or it does not, so a timing difference is a
logic difference. Amplitudes get a small relative tolerance because Kotlin computes in 32-bit
floats and this replay in 64-bit doubles: on this fixture they differ by at most 2.2e-7 relative
(measured 2026-12-30).

Run from the repository root:  python3 -m unittest discover -s tools/replay -v
"""
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import detector_v2_replay as replay_mod  # noqa: E402

GOLDEN = os.path.join(replay_mod.FX, 'expected', 'detector.json')
# float32 against float64. 1e-5 relative is about 50x the measured gap and ~0.0004 m/s^2 on a
# 35 m/s^2 peak: far below anything the severity bands could see, far above rounding noise.
REL = 1e-5

# The replay's keyword for each golden parameter. The replay runs on its own defaults and checks
# them against the golden file, rather than taking the values from it: a default changed in
# Kotlin alone must turn this test red, not be silently copied.
PARAMS = {
    'calibrationDurationMs': 'cal_ms',
    'peakFactor': 'peak_factor',
    'roughFactor': 'rough_factor',
    'floor': 'floor',
    'rollingWindowMs': 'window_ms',
    'endQuietMs': 'end_quiet',
    'minSegmentDurationMs': 'min_seg',
    'turnYawThresholdRadS': 'turn_yaw',
    'roughPatchDistanceM': 'patch_m',
}


def replay_defaults():
    import inspect
    sig = inspect.signature(replay_mod.replay)
    return {k: p.default for k, p in sig.parameters.items()}


class DetectorParityTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        with open(GOLDEN) as f:
            cls.golden = json.load(f)
        cls.cal, cls.segs, cls.patches = replay_mod.replay()

    def assertClose(self, expected, actual, what):
        self.assertLessEqual(abs(actual - expected), REL * max(1.0, abs(expected)),
                             '%s: replay %r, Kotlin %r' % (what, actual, expected))

    def test_parameters_match_the_kotlin_defaults(self):
        defaults = replay_defaults()
        for key, kw in PARAMS.items():
            self.assertEqual(float(defaults[kw]), float(self.golden['parameters'][key]), key)

    def test_calibration_matches(self):
        g = self.golden['calibration']
        self.assertEqual(g['peakCount'], self.cal['peaks'])
        self.assertEqual(g['cleanMs'], self.cal['cleanMs'])
        self.assertEqual(g['elapsedMs'], self.cal['elapsedMs'])
        self.assertTrue(g['windowFilled'])
        self.assertClose(g['mThreshold'], self.cal['M'], 'mThreshold')
        self.assertClose(g['dThreshold'], self.cal['D'], 'dThreshold')
        self.assertClose(g['meanPeak'], self.cal['meanPeak'], 'meanPeak')
        self.assertClose(g['maxRoughness'], self.cal['maxRough'], 'maxRoughness')

    def test_segments_match(self):
        g = self.golden['segments']
        self.assertEqual(len(g), len(self.segs), 'segment count')
        for i, (exp, (start, dur, peak, rms)) in enumerate(zip(g, self.segs)):
            self.assertEqual(exp['startNs'], start, 'segment %d start' % i)
            self.assertEqual(exp['durationNs'], dur, 'segment %d duration' % i)
            self.assertClose(exp['peakM'], peak, 'segment %d peak_m' % i)
            self.assertClose(exp['rmsM'], rms, 'segment %d rms_m' % i)

    def test_patches_match(self):
        g = self.golden['patches']
        self.assertEqual(len(g), len(self.patches), 'patch count')
        for i, (exp, p) in enumerate(zip(g, self.patches)):
            self.assertEqual(exp['startNs'], p['start'], 'patch %d start' % i)
            self.assertEqual(exp['endNs'], p['end'], 'patch %d end' % i)
            self.assertEqual(exp['segmentCount'], p['segs'], 'patch %d segments' % i)
            self.assertEqual(exp['trigger'], p['trig'], 'patch %d trigger' % i)
            self.assertClose(exp['lengthM'], p['len'], 'patch %d length' % i)
            self.assertClose(exp['peakM'], p['peak'], 'patch %d peak' % i)
            self.assertClose(exp['maxD'], p['maxD'], 'patch %d maxD' % i)


if __name__ == '__main__':
    unittest.main()
