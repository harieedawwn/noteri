# Pen offset v2: follows the grip and the screen rotation

## Why v1 drifts
`PenOffset` is one affine map in window px. It ignores two things that move the error:
- **Pen tilt**: the reported point slides along the direction the pen leans. Calibrating in one grip fixes that grip only.
- **Screen rotation**: one map is stored for portrait and landscape, but its coefficients only make sense in the rotation
  they were measured in.

## Model
`target = A·raw + c + ka·h + kb·h⊥`, per rotation (0/90/180/270) and per input type.
- Stylus tilt `θ = AXIS_TILT` (0 = upright), orientation `φ = AXIS_ORIENTATION` (0 = towards the top of the screen,
  clockwise). `h = min(tan θ, 1.7) · (sin φ, −cos φ)`, `h⊥ = (−h.y, h.x)`, both minus the mean `h0` of the calibration taps,
  so the usual grip gets exactly the v1 result.
- `ka, kb` (px) come from a ridge least-squares fit on the residuals of the affine fit. Clamp each to ±3 mm in px. Use 0
  when the taps' tilt spread is below 8° or the fit does not reduce the leave-one-out error: then behaviour = v1.
- `A, c` keep today's fit (`PenOffsetFit`).

## At run time (`InputFeed`, the only place)
- Still exactly one matrix per MotionEvent, applied by `MotionEvent.transform`; only its translation changes. No
  allocation per event, no smoothing or resampling of positions.
- Tilt is low-passed (time constant 120 ms), starting from the DOWN sample's own value, so the correction never jumps
  inside a stroke. Predicted events use the same matrix. Eraser and hover ring use the same function.
- Switch "Bù theo độ nghiêng" on the calibration screen, on by default only after a tilt calibration succeeded. Off =
  byte-for-byte v1. This is the A/B switch HANDOFF §4 rule 1 asks for; the user explicitly requested this change.

## Pens without tilt (rubber tips, many cheap capacitive pens report as a finger, tilt always 0)
Nothing can measure the grip, so make re-aiming instant:
- **Kiểu cầm**: up to 3 saved offsets per input type ("Ngồi bàn", "Nằm", "Tay tựa", renamable), switched with one tap in
  the pen popover.
- **Canh nhanh**: one entry in the pen popover; a cross appears near the middle of the page, the user taps it 3 times in the
  current grip, only the translation of the active grip is updated, with undo.

## Calibration screen
1. The five targets as now. 2. Only if the pen reports tilt: the centre target again, four times, with a small picture of the
pen leaning left, right, towards the user and upright; the live tilt dot must move into the zone before a tap counts.
3. "Viết thử" as now. The screen says plainly what the pen supports: "Bút này có báo độ nghiêng" / "Bút này không báo độ
nghiêng, hãy dùng Kiểu cầm". A rotation with no calibration of its own shows "Chưa canh cho màn hình ngang" and uses no offset
from the other rotation except the plain translation rotated into the new frame.
Old saved values migrate as grip 1 of the rotation in use at first start.
