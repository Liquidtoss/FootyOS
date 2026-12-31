# Movement clips

Every exercise and all three dribbling moves play as a short silent video, 720 × 720. New clips must play at
60 frames a second; the older ones play at 30. They live in
`core/clips/src/main/res/raw` and play offline.

- `Demo.kt` pairs each movement with its clip, the main muscles worked and a note. A new exercise needs an entry there.
- `DemoPlayer.kt` plays the clip in a loop. It holds a video decoder only while the app is on screen. `DemoPlayer` is the
  player with its own pause and speed buttons, used in the dialogs. `ExerciseClip` is the bare clip the guided player fills
  its upper half with.
- On the Ball page each move is a tile. A tap opens the move in a dialog with its clip, and the wing can be chosen there.
- A movement can have several angles to choose from. `Demo.angles` lists them, and the first one opens.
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
`FigureCredit.kt` does. The public drill clips use Anderson Rohr's motion capture, which allows commercial use but not passing
on the recordings themselves, so the recordings stay out of this repository.

## Private clips

Some clips are for personal use only, so they stay out of git in `core/clips/private/res/raw`. When that folder exists, the
build uses it and `src/privateClips`: the cut inside then has four angles. Without it the build uses `src/publicClips`,
which shows the public cut inside clip. Never commit the private folder, and don't share an app built with it.

## The earlier 3D figure

The live 3D viewer and its models were replaced by these clips. They remain in git: the last improved version is on the
`feat/teaching-figure` branch, and the Blender sources are still in `assets/training3d`.
