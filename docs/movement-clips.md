# Movement clips

Every exercise and all three dribbling moves play as a short silent video, 720 × 720 at 30 frames a second. They live in
`core/clips/src/main/res/raw` and play offline.

- `Demo.kt` pairs each movement with its clip, the main muscles worked and a note. A new exercise needs an entry there.
- `DemoPlayer.kt` plays the clip in a loop. It holds a video decoder only while the app is on screen.
- The feint and the cut inside were made for the right wing. The left wing sees them mirrored.
- Playing a clip never counts reps or moves the workout timer.

## Making or replacing a clip

- Exercises repeat without a visible seam: the last frame leads into the first.
- Drills travel, so they fade in from the plain backdrop and back out to it.
- The backdrop is `#D7D7D7`, the same colour the player shows while a clip loads.
- Save H.264 in an MP4 file, with no sound and a keyframe at least every two seconds.

No coach has checked the form in the clips.

## Credit

The figure is adapted from "Male anatomy figure" by C.J..Goldman (CC BY 4.0). The app must show this credit, and
`FigureCredit.kt` does. The drills start from Anderson Rohr's motion capture, which allows commercial use but not passing
on the recordings themselves, so the recordings stay out of this repository.

## The earlier 3D figure

The live 3D viewer and its models were replaced by these clips. They remain in git: the last improved version is on the
`feat/teaching-figure` branch, and the Blender sources are still in `assets/training3d`.
