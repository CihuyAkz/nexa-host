# Liquid Glass reference

Reference project: https://github.com/ybouane/liquidglass

The referenced project is a web library that renders liquid-glass panels with WebGL shaders. It is not a Jetpack Compose library and is not imported directly into this Android application.

NexaHost uses a native Jetpack Compose visual adaptation of selected ideas from the reference exclusively for the bottom navigation bar:

- A translucent layered navigation surface.
- Curved rim and edge highlights.
- Radial reflected-light accents.
- A brighter selected destination.

The effect is limited to the three navigation destinations: Home, Dashboard, and About. Buttons, dialogs, forms, and server cards use regular Material controls or simple dark surfaces and do not use the Liquid Glass effect.

The original project is MIT licensed. This note credits the reference implementation and distinguishes it from the native adaptation in NexaHost.
