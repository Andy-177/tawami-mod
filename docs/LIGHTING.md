# Vehicle lamps

H cycles off, low and high beams. J and K toggle the corresponding
indicator, U toggles both together and I toggles fog lights. Selecting a
new direction replaces the old selection and starts lit. Reset clears all
switches. Controls are local to the driven vehicle.

## Data and timing

The selected JBeam parts are merged before GlowMapCompiler binds simpleFunction
strings and signed numeric weights to LampCircuit signals. Unknown terms contribute
zero. Scripts, custom electrics and smoothers are not executed. The public
[glow map tables](https://documentation.beamng.com/modding/vehicle/sections/glowmaps/)
give the boundaries. A sum at or below 0.0001 selects off. At 0.5 or higher
on_intense takes priority over on. A positive on_max scales the emission
linearly up to unity. Without it a lit variant uses full strength.

PhysicsWorld commits filtered pedal position, first-drive reverse selection
and engine state once per completed step on the caller thread. Controls and
rendering share that thread. No per-substep light work or network packets.
Each vehicle owns its outputs. Deformation takes priority over lamp variants.

## Defaults and limits

- [UN Regulation 48, 6.5.9 and 6.6](https://eur-lex.europa.eu/eli/reg/2021/1718/oj/eng)
  provides a reference range of 90 ± 30 flashes per minute and synchronized
  hazard lamps. Tawami chooses 90 with equal on and off times in simulation
  time. Display transitions are quantized to completed steps.
- [Signal names](https://documentation.beamng.com/modding/vehicle/vehicle_system/electrics/)
  follow the public format. Engine running approximates ignition. DRL is
  enabled with a running engine and no headlamps or fog lights. Positive
  filtered service brake lights the stop lamps. No battery or fuel model.
- [Material fields](https://documentation.beamng.com/modding/file_formats/materials/)
  come from the first active stage containing an emissive map. Its tint and
  texture form a cached additive plan. An explicitly nonpositive intensity
  disables emission. Positive nits are not calibrated to Minecraft exposure.
  Constant emissive maps also work without switch rules. No light is cast
  onto the world.

For a visual check, compare two identical vehicles at night with only one
signalling. Check the lens from both sides, brake and reverse separately,
then reset. Confirm an unavailable mask never produces a solid white panel.
Repeat with each supported skinning path.
