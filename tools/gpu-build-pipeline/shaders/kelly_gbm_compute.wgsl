struct KellyParams {
  kelly_fraction: f32,
  win_payoff: f32,
  loss_payoff: f32,
  path_count: u32,
};

@group(0) @binding(0) var<uniform> params: KellyParams;
@group(0) @binding(1) var<storage, read> shock_outcomes: array<f32>;
@group(0) @binding(2) var<storage, read_write> log_equity: array<f32>;

@compute @workgroup_size(64)
fn cs_main(@builtin(global_invocation_id) gid: vec3<u32>) {
  let idx = gid.x;
  if (idx >= params.path_count) {
    return;
  }
  let outcome = shock_outcomes[idx];
  let step_mult = max(0.02, 1.0 + params.kelly_fraction * outcome);
  log_equity[idx] = log_equity[idx] + log(step_mult);
}
