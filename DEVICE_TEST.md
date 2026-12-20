# Phase 0 · Lenovo test card

Allow about 5–10 minutes. Use the bundled pen and a quiet blank pad. Never test with private information.

1. **Open Settings → About device in Local.** Note model, Android/API, pixels, density, active Hz and window size. If the window is narrow, scroll down to the pad. Check that the label, values and buttons are readable in portrait and landscape. On the tablet choose landscape for the remaining steps.
2. **Check the pen signals.** Leave Stylus only selected. Rest a palm, draw slowly and quickly, press lightly and firmly, tilt, hover, press the barrel button and try the other end. Expect a continuous line, varying pressure and no extra finger marks. A dash means unobserved. Record missing signals. The barrel and eraser are measured only. They do not erase in this build.
3. **Measure a fresh session.** Relaunch, draw small circles and long diagonals for 30 seconds, then pause. Record p95, sample count, missed reports and displayed Hz. The working target is below 1000 / Hz milliseconds (16.67 at 60 Hz, 8.33 at 120 Hz). This measures app frames during stylus contact. A small count, many missed reports or variable refresh makes the result inconclusive. Independently note visible lag, jumps, flicker on lift and hand discomfort. Clear before 100 strokes.
4. **Optional Google SDK trial.** Install Lab if comfortable with [Google ML Kit metrics](https://developers.google.com/ml-kit/terms). Open the same screen. Record Gemini Nano status. Unavailable is an acceptable outcome. Download English over Wi-Fi, wait for Ready, then switch to airplane mode. Use natural, slightly messy handwriting to write each displayed sample exactly once. Lift the pen, wait for the stroke counter, then tap Score sample and clear. Record exact and normalized totals and any substitutions before leaving. No handwriting goes to an AI provider. Only scores and mismatches are needed.
5. **Review the seven designs.** Check pen reach, which edge should hold the dock, PDF readability, signature controls, split proportions and the cloud warning. Send approval or changes before editor implementation.

## Reply template

```
Model / Android / API / Hz / window
Stylus / pressure range / tilt / hover / barrel / eraser
p95 ms / frame count / missed reports / perceived lag
Nano status / English model status / airplane mode result
Exact __/10 / normalized __/10 / missed examples
Design approval or changes
Issue / steps / expected / observed
```

Android screenshots may include unrelated notifications. Crop those before sharing. Do not send keys, original documents or signatures.
