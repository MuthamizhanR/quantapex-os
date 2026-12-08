LAB_SOURCE = '''# Lab 2: Micrograd Reverse-Mode Autograd Engine From Scratch (Karpathy Style)
import math

class Value:
    __slots__ = ("data", "grad", "_backward", "_prev", "label")

    def __init__(self, data: float, _children=(), label: str = ""):
        self.data = float(data)
        self.grad = 0.0
        self._backward = lambda: None
        self._prev = set(_children)
        self.label = label

    def __add__(self, other):
        other = other if isinstance(other, Value) else Value(other)
        out = Value(self.data + other.data, (self, other))
        def _backward():
            self.grad += 1.0 * out.grad
            other.grad += 1.0 * out.grad
        out._backward = _backward
        return out

    def __mul__(self, other):
        other = other if isinstance(other, Value) else Value(other)
        out = Value(self.data * other.data, (self, other))
        def _backward():
            self.grad += other.data * out.grad
            other.grad += self.data * out.grad
        out._backward = _backward
        return out

    def __sub__(self, other):
        other = other if isinstance(other, Value) else Value(other)
        return self + (other * -1.0)

    def tanh(self):
        t = math.tanh(self.data)
        out = Value(t, (self,))
        def _backward():
            self.grad += (1.0 - t * t) * out.grad
        out._backward = _backward
        return out

    def backward(self):
        topo, visited = [], set()
        def build(v):
            if v not in visited:
                visited.add(v)
                for child in v._prev:
                    build(child)
                topo.append(v)
        build(self)
        self.grad = 1.0
        for node in reversed(topo):
            node._backward()

# Predict next-tick return direction from Order Flow Imbalance (x1) & Microprice Skew (x2)
x1, x2 = Value(0.80, label="OFI"), Value(-0.35, label="Skew")
w1, w2, b = Value(0.45, label="w1"), Value(-0.60, label="w2"), Value(0.05, label="b")
target = 0.75

for step in range(8):
    for p in (w1, w2, b):
        p.grad = 0.0
    pred = (x1 * w1 + x2 * w2 + b).tanh()
    diff = pred - target
    loss = diff * diff
    loss.backward()
    lr = 0.25
    for p in (w1, w2, b):
        p.data -= lr * p.grad
    print(f"Step {step}: pred={pred.data:+.4f}  loss={loss.data:.6f}  grads=({w1.grad:+.4f}, {w2.grad:+.4f}, {b.grad:+.4f})")
'''
