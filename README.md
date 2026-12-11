# time-series-
Simulated the runway tick-by-tick using a priority queue ordered by priority, arrival time, and input order. At each tick, completions/blocks resolve first, followed by ordered commands to handle preemptions, inspections, and T queries in O(T log N).
