struct OrbUniforms {
  resolution: vec2<f32>,
  time: f32,
  spread: f32,
  primary_color: vec4<f32>,
};

@group(0) @binding(0) var<uniform> u: OrbUniforms;

@fragment
fn fs_main(@builtin(position) pos: vec4<f32>) -> @location(0) vec4<f32> {
  let uv = (pos.xy - 0.5 * u.resolution) / max(u.resolution.y, 1.0);
  var accum = 0.0;
  for (var i: i32 = 0; i < 3; i = i + 1) {
    let phase = f32(i) * 2.0943951;
    let center = vec2<f32>(cos(u.time * 2.4 + phase), sin(u.time * 2.4 + phase)) * u.spread;
    let dist = length(uv - center);
    accum = accum + (0.018 / max(dist * dist + 0.008, 0.001));
  }
  let glow = clamp(accum * 0.35, 0.0, 1.0);
  return vec4<f32>(u.primary_color.rgb * glow, glow);
}
