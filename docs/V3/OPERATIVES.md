# Breachwire · 72 Operatives

[Match gallery](PREVIEW.md) · [Heroes](HEROES.md) · [Operatives](OPERATIVES.md) · [Shop and loadouts](LOADOUTS.md) · [Venues](VENUES.md)

Snapshot of the in-game definitions at `305c456`. Sample data comes from the `southbank` world with 360 fixtures per sport over two seasonal pools. Run ContentSurveyTest with `V3_SURVEY=360` to reproduce the counts. Numbers describe one simulation sample. Team strength, teammates, opponents and the choice of tactics affect every result.

The four slots are two standard actions, a signature and a charged special. Flash, smoke and scan durations are measured in quarter-second ticks. Damage and shielding use points. Universal grenades are separate purchases. Roles show draft preferences. Picks count player appearances and win rate uses the final match result. Many characters share effect families.

[Entry Fragger](#entry-fragger) · [Secondary Fragger](#secondary-fragger) · [Sniper](#sniper) · [Lurker](#lurker) · [Utility Support](#utility-support) · [Anchor](#anchor)

## Entry Fragger

| Character | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- |
| **Sable**<br>Assault | Sable Glare · FLASH 2<br>Sable Scatter · FRAG 25<br>Sunspot · FLASH 4<br>Sable Guard · SHIELD 36 | 26 | 53.8% |
| **Rivet**<br>Assault | Rivet Scatter · FRAG 24<br>Rivet Guard · SHIELD 22<br>Afterglow · FLASH 4<br>Rivet Pulse · DRONE 11 | 72 | 48.6% |
| **Saber**<br>Recon | Saber Guard · SHIELD 21<br>Saber Scatter · FRAG 25<br>Saber Fog · SMOKE 8<br>Saber Pulse · DRONE 11 | 99 | 52.5% |
| **Apex**<br>Recon | Apex Fog · SMOKE 6<br>Apex Guard · SHIELD 22<br>Apex Pulse · DRONE 8<br>Apex Scatter · FRAG 37 | 86 | 38.4% |
| **Wick**<br>Control | Wick Scatter · FRAG 24<br>Wick Pulse · DRONE 7<br>Wick Guard · SHIELD 23<br>Wick Fog · SMOKE 10 | 16 | 43.8% |
| **Krait**<br>Control | Krait Pulse · DRONE 6<br>Krait Fog · SMOKE 7<br>Krait Scatter · FRAG 26<br>Krait Guard · SHIELD 36 | 71 | 54.9% |
| **Amp**<br>Sentinel | Amp Fog · SMOKE 6<br>Amp Pulse · DRONE 7<br>Amp Glare · FLASH 4<br>Amp Guard · SHIELD 36 | 105 | 46.7% |
| **Ink**<br>Sentinel | Ink Glare · FLASH 2<br>Ink Fog · SMOKE 7<br>Ink Guard · SHIELD 23<br>Ink Pulse · DRONE 11 | 71 | 54.9% |
| **Cinder**<br>Breach | Cinder Pulse · DRONE 6<br>Cinder Guard · SHIELD 22<br>Cinder Fog · SMOKE 8<br>Cinder Glare · FLASH 3 | 19 | 36.8% |
| **Haste**<br>Breach | Haste Guard · SHIELD 21<br>Haste Glare · FLASH 3<br>Haste Pulse · DRONE 8<br>Haste Fog · SMOKE 10 | 68 | 51.5% |
| **Switch**<br>Utility | Switch Glare · FLASH 2<br>Switch Guard · SHIELD 22<br>Switch Scatter · FRAG 26<br>Switch Fog · SMOKE 10 | 19 | 42.1% |
| **Razor**<br>Utility | Razor Scatter · FRAG 24<br>Razor Glare · FLASH 3<br>Razor Fog · SMOKE 8<br>Razor Guard · SHIELD 36 | 68 | 61.8% |

## Secondary Fragger

| Character | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- |
| **Latch**<br>Recon | Latch Scatter · FRAG 24<br>Latch Pulse · DRONE 7<br>Shatter · FRAG 44<br>Latch Fog · SMOKE 10 | 94 | 55.3% |
| **Slate**<br>Recon | Slate Pulse · DRONE 6<br>Slate Fog · SMOKE 7<br>Cluster · FRAG 42<br>Slate Guard · SHIELD 36 | 39 | 43.6% |
| **Finch**<br>Control | Finch Fog · SMOKE 6<br>Finch Pulse · DRONE 7<br>Finch Glare · FLASH 4<br>Finch Guard · SHIELD 36 | 35 | 60.0% |
| **Orbit**<br>Control | Orbit Glare · FLASH 2<br>Orbit Fog · SMOKE 7<br>Orbit Guard · SHIELD 23<br>Orbit Pulse · DRONE 11 | 53 | 62.3% |
| **Teller**<br>Sentinel | Teller Pulse · DRONE 6<br>Teller Guard · SHIELD 22<br>Teller Fog · SMOKE 8<br>Teller Glare · FLASH 3 | 43 | 41.9% |
| **Choir**<br>Sentinel | Choir Guard · SHIELD 21<br>Choir Glare · FLASH 3<br>Choir Pulse · DRONE 8<br>Choir Fog · SMOKE 10 | 113 | 46.9% |
| **Moth**<br>Breach | Moth Glare · FLASH 2<br>Moth Guard · SHIELD 22<br>Moth Scatter · FRAG 26<br>Moth Fog · SMOKE 10 | 64 | 50.0% |
| **Sweep**<br>Breach | Sweep Scatter · FRAG 24<br>Sweep Glare · FLASH 3<br>Sweep Fog · SMOKE 8<br>Sweep Guard · SHIELD 36 | 55 | 43.6% |
| **Lens**<br>Utility | Lens Guard · SHIELD 21<br>Lens Fog · SMOKE 7<br>Lens Glare · FLASH 4<br>Lens Scatter · FRAG 37 | 31 | 45.2% |
| **Echo**<br>Utility | Echo Fog · SMOKE 6<br>Echo Scatter · FRAG 25<br>Echo Guard · SHIELD 23<br>Echo Glare · FLASH 3 | 54 | 50.0% |
| **Kite**<br>Assault | Kite Glare · FLASH 2<br>Kite Guard · SHIELD 22<br>Kite Scatter · FRAG 26<br>Kite Fog · SMOKE 10 | 44 | 47.7% |
| **Trace**<br>Assault | Trace Scatter · FRAG 24<br>Trace Glare · FLASH 3<br>Trace Fog · SMOKE 8<br>Trace Guard · SHIELD 36 | 95 | 50.5% |

## Sniper

| Character | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- |
| **Pip**<br>Control | Pip Pulse · DRONE 6<br>Pip Guard · SHIELD 22<br>Spotter · DRONE 12<br>Pip Glare · FLASH 3 | 34 | 47.1% |
| **Lynx**<br>Control | Lynx Guard · SHIELD 21<br>Lynx Glare · FLASH 3<br>Echo · DRONE 12<br>Lynx Fog · SMOKE 10 | 29 | 62.1% |
| **Gaze**<br>Sentinel | Gaze Glare · FLASH 2<br>Gaze Guard · SHIELD 22<br>Gaze Scatter · FRAG 26<br>Gaze Fog · SMOKE 10 | 39 | 56.4% |
| **Kilo**<br>Sentinel | Kilo Scatter · FRAG 24<br>Kilo Glare · FLASH 3<br>Kilo Fog · SMOKE 8<br>Kilo Guard · SHIELD 36 | 105 | 51.4% |
| **Line**<br>Breach | Line Guard · SHIELD 21<br>Line Fog · SMOKE 7<br>Line Glare · FLASH 4<br>Line Scatter · FRAG 37 | 143 | 52.4% |
| **Spur**<br>Breach | Spur Fog · SMOKE 6<br>Spur Scatter · FRAG 25<br>Spur Guard · SHIELD 23<br>Spur Glare · FLASH 3 | 77 | 39.0% |
| **Fadeout**<br>Utility | Fadeout Scatter · FRAG 24<br>Fadeout Fog · SMOKE 7<br>Fadeout Pulse · DRONE 8<br>Fadeout Glare · FLASH 3 | 47 | 51.1% |
| **Tide**<br>Utility | Tide Pulse · DRONE 6<br>Tide Scatter · FRAG 25<br>Tide Glare · FLASH 4<br>Tide Fog · SMOKE 10 | 59 | 54.2% |
| **Frame**<br>Assault | Frame Guard · SHIELD 21<br>Frame Fog · SMOKE 7<br>Frame Glare · FLASH 4<br>Frame Scatter · FRAG 37 | 96 | 50.0% |
| **Bore**<br>Assault | Bore Fog · SMOKE 6<br>Bore Scatter · FRAG 25<br>Bore Guard · SHIELD 23<br>Bore Glare · FLASH 3 | 58 | 43.1% |
| **Salt**<br>Recon | Salt Scatter · FRAG 24<br>Salt Fog · SMOKE 7<br>Salt Pulse · DRONE 8<br>Salt Glare · FLASH 3 | 22 | 45.5% |
| **Quill**<br>Recon | Quill Pulse · DRONE 6<br>Quill Scatter · FRAG 25<br>Quill Glare · FLASH 4<br>Quill Fog · SMOKE 10 | 11 | 54.5% |

## Lurker

| Character | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- |
| **Mako**<br>Sentinel | Mako Guard · SHIELD 21<br>Mako Fog · SMOKE 7<br>Vapour · SMOKE 10<br>Mako Scatter · FRAG 37 | 14 | 35.7% |
| **Flint**<br>Sentinel | Flint Fog · SMOKE 6<br>Flint Scatter · FRAG 25<br>Blackout · SMOKE 10<br>Flint Glare · FLASH 3 | 140 | 48.6% |
| **Vise**<br>Breach | Vise Scatter · FRAG 24<br>Vise Fog · SMOKE 7<br>Vise Pulse · DRONE 8<br>Vise Glare · FLASH 3 | 38 | 57.9% |
| **Wax**<br>Breach | Wax Pulse · DRONE 6<br>Wax Scatter · FRAG 25<br>Wax Glare · FLASH 4<br>Wax Fog · SMOKE 10 | 40 | 52.5% |
| **Kitefin**<br>Utility | Kitefin Fog · SMOKE 6<br>Kitefin Glare · FLASH 3<br>Kitefin Scatter · FRAG 26<br>Kitefin Pulse · DRONE 11 | 38 | 42.1% |
| **Cairnwood**<br>Utility | Cairnwood Glare · FLASH 2<br>Cairnwood Pulse · DRONE 7<br>Cairnwood Fog · SMOKE 8<br>Cairnwood Scatter · FRAG 37 | 45 | 48.9% |
| **Sentry**<br>Assault | Sentry Scatter · FRAG 24<br>Sentry Fog · SMOKE 7<br>Sentry Pulse · DRONE 8<br>Sentry Glare · FLASH 3 | 66 | 54.5% |
| **Arc**<br>Assault | Arc Pulse · DRONE 6<br>Arc Scatter · FRAG 25<br>Arc Glare · FLASH 4<br>Arc Fog · SMOKE 10 | 100 | 46.0% |
| **Coil**<br>Recon | Coil Fog · SMOKE 6<br>Coil Glare · FLASH 3<br>Coil Scatter · FRAG 26<br>Coil Pulse · DRONE 11 | 106 | 48.1% |
| **Ladle**<br>Recon | Ladle Glare · FLASH 2<br>Ladle Pulse · DRONE 7<br>Ladle Fog · SMOKE 8<br>Ladle Scatter · FRAG 37 | 21 | 57.1% |
| **Lockbeam**<br>Control | Lockbeam Pulse · DRONE 6<br>Lockbeam Glare · FLASH 3<br>Lockbeam Guard · SHIELD 23<br>Lockbeam Scatter · FRAG 37 | 31 | 61.3% |
| **Banner**<br>Control | Banner Guard · SHIELD 21<br>Banner Pulse · DRONE 7<br>Banner Scatter · FRAG 26<br>Banner Glare · FLASH 3 | 81 | 51.9% |

## Utility Support

| Character | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- |
| **Splice**<br>Breach | Splice Fog · SMOKE 6<br>Splice Glare · FLASH 3<br>Pulse mesh · SHIELD 39<br>Splice Pulse · DRONE 11 | 43 | 41.9% |
| **Wisp**<br>Breach | Wisp Glare · FLASH 2<br>Wisp Pulse · DRONE 7<br>Shell · SHIELD 41<br>Wisp Scatter · FRAG 37 | 43 | 48.8% |
| **Grit**<br>Utility | Grit Pulse · DRONE 6<br>Grit Glare · FLASH 3<br>Grit Guard · SHIELD 23<br>Grit Scatter · FRAG 37 | 60 | 45.0% |
| **Torque**<br>Utility | Torque Guard · SHIELD 21<br>Torque Pulse · DRONE 7<br>Torque Scatter · FRAG 26<br>Torque Glare · FLASH 3 | 62 | 56.5% |
| **Ram**<br>Assault | Ram Fog · SMOKE 6<br>Ram Glare · FLASH 3<br>Ram Scatter · FRAG 26<br>Ram Pulse · DRONE 11 | 41 | 61.0% |
| **Roar**<br>Assault | Roar Glare · FLASH 2<br>Roar Pulse · DRONE 7<br>Roar Fog · SMOKE 8<br>Roar Scatter · FRAG 37 | 54 | 37.0% |
| **Smelt**<br>Recon | Smelt Pulse · DRONE 6<br>Smelt Glare · FLASH 3<br>Smelt Guard · SHIELD 23<br>Smelt Scatter · FRAG 37 | 100 | 57.0% |
| **Crank**<br>Recon | Crank Guard · SHIELD 21<br>Crank Pulse · DRONE 7<br>Crank Scatter · FRAG 26<br>Crank Glare · FLASH 3 | 41 | 43.9% |
| **Cutter**<br>Control | Cutter Glare · FLASH 2<br>Cutter Scatter · FRAG 25<br>Cutter Pulse · DRONE 8<br>Cutter Guard · SHIELD 36 | 34 | 55.9% |
| **Valve**<br>Control | Valve Scatter · FRAG 24<br>Valve Guard · SHIELD 22<br>Valve Glare · FLASH 4<br>Valve Pulse · DRONE 11 | 101 | 46.5% |
| **Hush**<br>Sentinel | Hush Guard · SHIELD 21<br>Hush Scatter · FRAG 25<br>Hush Fog · SMOKE 8<br>Hush Pulse · DRONE 11 | 103 | 49.5% |
| **Quarry**<br>Sentinel | Quarry Fog · SMOKE 6<br>Quarry Guard · SHIELD 22<br>Quarry Pulse · DRONE 8<br>Quarry Scatter · FRAG 37 | 38 | 57.9% |

## Anchor

| Character | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- |
| **Bulwark**<br>Utility | Bulwark Glare · FLASH 2<br>Bulwark Scatter · FRAG 25<br>Riot plate · SHIELD 47<br>Bulwark Guard · SHIELD 36 | 48 | 52.1% |
| **Gate**<br>Utility | Gate Scatter · FRAG 24<br>Gate Guard · SHIELD 22<br>Blast pack · FRAG 45<br>Gate Pulse · DRONE 11 | 138 | 58.7% |
| **Hive**<br>Assault | Hive Pulse · DRONE 6<br>Hive Glare · FLASH 3<br>Hive Guard · SHIELD 23<br>Hive Scatter · FRAG 37 | 41 | 39.0% |
| **Shade**<br>Assault | Shade Guard · SHIELD 21<br>Shade Pulse · DRONE 7<br>Shade Scatter · FRAG 26<br>Shade Glare · FLASH 3 | 39 | 46.2% |
| **Delta**<br>Recon | Delta Glare · FLASH 2<br>Delta Scatter · FRAG 25<br>Delta Pulse · DRONE 8<br>Delta Guard · SHIELD 36 | 101 | 52.5% |
| **Cradle**<br>Recon | Cradle Scatter · FRAG 24<br>Cradle Guard · SHIELD 22<br>Cradle Glare · FLASH 4<br>Cradle Pulse · DRONE 11 | 42 | 40.5% |
| **Vane**<br>Control | Vane Guard · SHIELD 21<br>Vane Scatter · FRAG 25<br>Vane Fog · SMOKE 8<br>Vane Pulse · DRONE 11 | 43 | 51.2% |
| **Belt**<br>Control | Belt Fog · SMOKE 6<br>Belt Guard · SHIELD 22<br>Belt Pulse · DRONE 8<br>Belt Scatter · FRAG 37 | 112 | 48.2% |
| **Drift**<br>Sentinel | Drift Scatter · FRAG 24<br>Drift Pulse · DRONE 7<br>Drift Guard · SHIELD 23<br>Drift Fog · SMOKE 10 | 26 | 42.3% |
| **Pin**<br>Sentinel | Pin Pulse · DRONE 6<br>Pin Fog · SMOKE 7<br>Pin Scatter · FRAG 26<br>Pin Guard · SHIELD 36 | 13 | 53.8% |
| **Ghostlight**<br>Breach | Ghostlight Fog · SMOKE 6<br>Ghostlight Pulse · DRONE 7<br>Ghostlight Glare · FLASH 4<br>Ghostlight Guard · SHIELD 36 | 98 | 48.0% |
| **Hook**<br>Breach | Hook Glare · FLASH 2<br>Hook Fog · SMOKE 7<br>Hook Guard · SHIELD 23<br>Hook Pulse · DRONE 11 | 19 | 47.4% |
