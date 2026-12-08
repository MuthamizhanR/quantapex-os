struct MetalUniforms {
  resolution: vec2<f32>,
  sheen_offset: f32,
  band_width: f32,
  tint: vec4<f32>,
};

@group(0) @binding(0) var<uniform> u: MetalUniforms;

@fragment
fn fs_main(@builtin(position) pos: vec4<f32>) -> @location(0) vec4<f32> {
  let uv = pos.xy / max(u.resolution, vec2<f32>(1.0, 1.0));
  let diag = (uv.x * 0.72 + uv.y * 0.69) - u.sheen_offset;
  let band = exp(-(diag * diag) / max(u.band_width * u.band_width, 0.0004));
  return vec4<f32>(u.tint.rgb * band, u.tint.a * band * 0.32);
}
