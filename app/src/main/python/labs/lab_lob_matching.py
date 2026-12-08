LAB_SOURCE = '''# Lab 3: Integer-Tick Price-Time Priority Limit Order Book & Microprice / OFI
from collections import deque

TICK_SIZE = 0.01  # Never store IEEE-754 floats as order-book dictionary keys!

class Order:
    __slots__ = ("oid", "side", "price_ticks", "qty")
    def __init__(self, oid: int, side: str, price_ticks: int, qty: int):
        self.oid = oid
        self.side = side
        self.price_ticks = price_ticks
        self.qty = qty

class LimitOrderBook:
    def __init__(self):
        self.bids: dict[int, deque[Order]] = {}
        self.asks: dict[int, deque[Order]] = {}
        self.trades: list[tuple[int, int]] = []

    def best_bid(self):
        return max(self.bids) if self.bids else None

    def best_ask(self):
        return min(self.asks) if self.asks else None

    def submit_limit(self, oid: int, side: str, price_ticks: int, qty: int):
        rem = qty
        if side == "BUY":
            while rem > 0 and self.asks and self.best_ask() <= price_ticks:
                ask_px = self.best_ask()
                q = self.asks[ask_px]
                head = q[0]
                fill = min(rem, head.qty)
                head.qty -= fill
                rem -= fill
                self.trades.append((ask_px, fill))
                if head.qty == 0:
                    q.popleft()
                if not q:
                    del self.asks[ask_px]
            if rem > 0:
                self.bids.setdefault(price_ticks, deque()).append(Order(oid, side, price_ticks, rem))
        else:
            while rem > 0 and self.bids and self.best_bid() >= price_ticks:
                bid_px = self.best_bid()
                q = self.bids[bid_px]
                head = q[0]
                fill = min(rem, head.qty)
                head.qty -= fill
                rem -= fill
                self.trades.append((bid_px, fill))
                if head.qty == 0:
                    q.popleft()
                if not q:
                    del self.bids[bid_px]
            if rem > 0:
                self.asks.setdefault(price_ticks, deque()).append(Order(oid, side, price_ticks, rem))

    def snapshot_metrics(self):
        bb, ba = self.best_bid(), self.best_ask()
        vb = sum(o.qty for o in self.bids[bb])
        va = sum(o.qty for o in self.asks[ba])
        pb, pa = bb * TICK_SIZE, ba * TICK_SIZE
        mid = 0.5 * (pb + pa)
        micro = (vb * pa + va * pb) / (vb + va)
        spread_bps = 1e4 * (pa - pb) / mid
        imbalance = (vb - va) / (vb + va)
        return mid, micro, spread_bps, imbalance

lob = LimitOrderBook()
lob.submit_limit(1, "BUY", 10000, 420)   # $100.00 x 420
lob.submit_limit(2, "BUY", 9999, 300)    # $99.99  x 300
lob.submit_limit(3, "SELL", 10002, 110)  # $100.02 x 110
lob.submit_limit(4, "SELL", 10003, 250)  # $100.03 x 250
mid, micro, bps, imb = lob.snapshot_metrics()
print(f"Pre-Sweep  -> Mid=${mid:.4f}  Microprice=${micro:.4f}  Spread={bps:.2f}bps  QueueImb={imb:+.3f}")

lob.submit_limit(5, "BUY", 10002, 90)    # Aggressive buy eats 90 of the 110 @ $100.02
mid2, micro2, bps2, imb2 = lob.snapshot_metrics()
print(f"Post-Sweep -> Mid=${mid2:.4f}  Microprice=${micro2:.4f}  Spread={bps2:.2f}bps  QueueImb={imb2:+.3f}")
print(f"Executed Trades (ticks, qty): {lob.trades}")
'''
