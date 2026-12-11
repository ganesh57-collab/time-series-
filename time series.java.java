import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {

    // Priority values: EMERGENCY(5) > INSPECTION(4) > LANDING(3) > TAKEOFF(2) > RESERVED(1)
    static final int PRIO_EMERGENCY = 5;
    static final int PRIO_INSPECTION = 4;
    static final int PRIO_LANDING = 3;
    static final int PRIO_TAKEOFF = 2;
    static final int PRIO_RESERVED = 1;

    static class Operation implements Comparable<Operation> {
        String id;
        int priority;
        int arrivalTime;
        int seqOrder;
        int remaining;
        boolean cancelled;
        boolean completed;

        Operation(String id, int priority, int arrivalTime, int seqOrder, int duration) {
            this.id = id;
            this.priority = priority;
            this.arrivalTime = arrivalTime;
            this.seqOrder = seqOrder;
            this.remaining = duration;
        }

        @Override
        public int compareTo(Operation other) {
            if (this.priority != other.priority) {
                return Integer.compare(other.priority, this.priority);
            }
            if (this.arrivalTime != other.arrivalTime) {
                return Integer.compare(this.arrivalTime, other.arrivalTime);
            }
            return Integer.compare(this.seqOrder, other.seqOrder);
        }
    }

    static class Command {
        String type;
        int time;
        String id;
        int duration;
        int inputOrder;

        Command(String type, int time, String id, int duration, int inputOrder) {
            this.type = type;
            this.time = time;
            this.id = id;
            this.duration = duration;
            this.inputOrder = inputOrder;
        }
    }

    static int commandOrderRank(String type) {
        switch (type) {
            case "CANCEL": return 1;
            case "BLOCK": return 2;
            case "EMERGENCY": return 3;
            case "LAND": return 4;
            case "TAKEOFF": return 5;
            case "RESERVE": return 6;
            default: return 7;
        }
    }

    public static void main(String[] args) throws IOException {
        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
        String firstLine = br.readLine();
        if (firstLine == null || firstLine.trim().isEmpty()) {
            return;
        }

        int n = Integer.parseInt(firstLine.trim());
        Map<Integer, List<Command>> commandsByTime = new HashMap<>();
        List<Integer> tQueries = new ArrayList<>();
        int maxQueryTime = -1;

        for (int i = 0; i < n; i++) {
            String line = br.readLine();
            if (line == null) break;
            StringTokenizer st = new StringTokenizer(line);
            if (!st.hasMoreTokens()) continue;

            String type = st.nextToken();
            int time = Integer.parseInt(st.nextToken());

            if (type.equals("T")) {
                tQueries.add(time);
                if (time > maxQueryTime) {
                    maxQueryTime = time;
                }
            } else if (type.equals("BLOCK")) {
                int duration = Integer.parseInt(st.nextToken());
                commandsByTime.computeIfAbsent(time, k -> new ArrayList<>())
                              .add(new Command(type, time, null, duration, i));
            } else if (type.equals("CANCEL")) {
                String id = st.nextToken();
                commandsByTime.computeIfAbsent(time, k -> new ArrayList<>())
                              .add(new Command(type, time, id, 0, i));
            } else {
                String id = st.nextToken();
                int duration = Integer.parseInt(st.nextToken());
                commandsByTime.computeIfAbsent(time, k -> new ArrayList<>())
                              .add(new Command(type, time, id, duration, i));
            }
        }

        if (tQueries.isEmpty()) {
            return;
        }

        Collections.sort(tQueries);

        PriorityQueue<Operation> waitQueue = new PriorityQueue<>();
        Map<String, Operation> activeOpsById = new HashMap<>();
        Operation runningOp = null;
        boolean isBlocked = false;
        int blockEnd = -1;
        int inspectionSeq = n + 1;

        int queryIdx = 0;
        StringBuilder out = new StringBuilder();

        for (int t = 0; t <= maxQueryTime; t++) {
            // 1. Advance time by 1 unit from (t-1) to t: process completions and block endings
            if (t > 0) {
                if (runningOp != null) {
                    runningOp.remaining--;
                    if (runningOp.remaining == 0) {
                        runningOp.completed = true;
                        if (runningOp.priority == PRIO_LANDING || runningOp.priority == PRIO_EMERGENCY) {
                            waitQueue.add(new Operation(null, PRIO_INSPECTION, t, inspectionSeq++, 2));
                        }
                        runningOp = null;
                    }
                }
                if (isBlocked && t >= blockEnd) {
                    isBlocked = false;
                }
            }

            // Clean cancelled operations at top of queue and start highest-priority if runway is free
            while (!waitQueue.isEmpty() && waitQueue.peek().cancelled) {
                waitQueue.poll();
            }
            if (!isBlocked && runningOp == null && !waitQueue.isEmpty()) {
                runningOp = waitQueue.poll();
            }

            // 2. Process all commands at timestamp t in specified priority order
            List<Command> cmds = commandsByTime.get(t);
            if (cmds != null) {
                cmds.sort((a, b) -> {
                    int rA = commandOrderRank(a.type);
                    int rB = commandOrderRank(b.type);
                    if (rA != rB) return Integer.compare(rA, rB);
                    return Integer.compare(a.inputOrder, b.inputOrder);
                });

                for (Command cmd : cmds) {
                    if (cmd.type.equals("CANCEL")) {
                        Operation target = activeOpsById.get(cmd.id);
                        if (target != null && !target.completed && !target.cancelled) {
                            target.cancelled = true;
                            if (runningOp == target) {
                                runningOp = null;
                            }
                        }
                    } else if (cmd.type.equals("BLOCK")) {
                        int newEnd = t + cmd.duration;
                        if (!isBlocked) {
                            isBlocked = true;
                            blockEnd = newEnd;
                            if (runningOp != null) {
                                waitQueue.add(runningOp);
                                runningOp = null;
                            }
                        } else if (newEnd > blockEnd) {
                            blockEnd = newEnd;
                        }
                    } else {
                        int prio = PRIO_RESERVED;
                        if (cmd.type.equals("EMERGENCY")) prio = PRIO_EMERGENCY;
                        else if (cmd.type.equals("LAND")) prio = PRIO_LANDING;
                        else if (cmd.type.equals("TAKEOFF")) prio = PRIO_TAKEOFF;

                        Operation op = new Operation(cmd.id, prio, t, cmd.inputOrder, cmd.duration);
                        activeOpsById.put(cmd.id, op);

                        if (!isBlocked && prio == PRIO_EMERGENCY && runningOp != null && runningOp.priority < PRIO_EMERGENCY) {
                            // Emergency preempts any non-emergency running operation immediately
                            waitQueue.add(runningOp);
                            runningOp = op;
                        } else {
                            waitQueue.add(op);
                        }
                    }
                }
            }

            // 3. Assign highest-priority waiting operation if runway is available
            while (!waitQueue.isEmpty() && waitQueue.peek().cancelled) {
                waitQueue.poll();
            }
            if (!isBlocked && runningOp == null && !waitQueue.isEmpty()) {
                runningOp = waitQueue.poll();
            }

            // 4. Answer all T queries at timestamp t
            int stateCode = 2; // FREE, RESERVED, LANDING, or TAKEOFF
            if (isBlocked || (runningOp != null && (runningOp.priority == PRIO_INSPECTION || runningOp.priority == PRIO_EMERGENCY))) {
                stateCode = 3; // INSPECTION, BLOCKED, or EMERGENCY
            }

            while (queryIdx < tQueries.size() && tQueries.get(queryIdx) == t) {
                out.append(stateCode).append('\n');
                queryIdx++;
            }
        }

        System.out.print(out.toString());
    }
}
