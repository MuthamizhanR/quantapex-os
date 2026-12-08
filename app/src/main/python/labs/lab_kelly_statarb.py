LAB_SOURCE = '''# Lab 4: Ergodic Fractional Kelly Sizing & Deflated Sharpe Ratio (Bailey-Lopez de Prado)
import math
import numpy as np

rng = np.random.default_rng(42)

# Asymmetric edge: p=54% win probability, b=1.10 payoff ratio
p, b = 0.54, 1.10
f_kelly = p - (1.0 - p) / b
print(f"Exact Full-Kelly Fraction f* = {f_kelly:.4f} ({f_kelly*100:.2f}% capital per trade)")

T, PATHS = 400, 300
wins = rng.random((PATHS, T)) < p
outcomes = np.where(wins, b, -1.0)

for label, mult in [("0.5x Half-Kelly", 0.5), ("1.0x Full-Kelly", 1.0), ("2.0x Over-Kelly", 2.0)]:
    f = f_kelly * mult
    equity = np.cumprod(1.0 + f * outcomes, axis=1)
    terminal = equity[:, -1]
    peaks = np.maximum.accumulate(equity, axis=1)
    max_dd = np.max((peaks - equity) / peaks, axis=1)
    print(f"{label:<16} -> Median={np.median(terminal):7.2f}x  Mean={np.mean(terminal):7.2f}x  MedianMaxDD={np.median(max_dd)*100:5.1f}%")

# Bailey & Lopez de Prado Expected Max Sharpe under K=100 pure-noise backtest trials
K = 100
euler_gamma = 0.5772156649
# Standard normal quantile approx via inverse erfc-free rational approximation
z1 = math.sqrt(2.0 * math.log(K))
expected_noise_max_sr = (1.0 - euler_gamma) * z1 + euler_gamma * math.sqrt(2.0 * math.log(K * math.e))
print(f"Expected False-Positive Annualized Sharpe across K={K} pure-noise trials: ~{expected_noise_max_sr:.2f}")
'''
