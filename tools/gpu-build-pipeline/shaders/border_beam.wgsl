struct BeamUniforms {
  resolution: vec2<f32>,
  time: f32,
  corner_radius: f32,
  beam_color: vec4<f32>,
};

@group(0) @binding(0) var<uniform> u: BeamUniforms;

@fragment
fn fs_main(@builtin(position) pos: vec4<f32>) -> @location(0) vec4<f32> {
  let uv = (pos.xy - 0.5 * u.resolution) / max(u.resolution.y, 1.0);
  let angle = atan2(uv.y, uv.x);
  let head = fract(u.time * 0.28) * 6.2831853 - 3.1415926;
  let delta = abs(atan2(sin(angle - head), cos(angle - head)));
  let intensity = pow(max(0.0, cos(min(delta, 1.5707963))), 4.0);
  return vec4<f32>(u.beam_color.rgb * intensity, u.beam_color.a * intensity);
}
