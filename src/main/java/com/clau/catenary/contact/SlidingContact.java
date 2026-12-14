package com.clau.catenary.contact;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;

/** Joins one terminal of a moving block to one or two nodes of the fixed grid, with resistances that follow the movement. */
public class SlidingContact {
    /** Smallest relative change worth handing to the solver. */
    private static final double RESISTANCE_STEP = 1e-3;

    private final IWireEndpoint self;
    private final Link[] links = {new Link(), new Link()};
    private double current;

    public SlidingContact(BlockPos pos, int terminal) {
        this.self = new BlockWireEndpoint(pos, terminal);
    }

    public void connect(Level level, IWireEndpoint a, float resistanceA, @Nullable IWireEndpoint b, float resistanceB) {
        // Read before touching anything: the voltages still belong to the old resistances.
        current = links[0].current() + links[1].current();
        // Keep whichever link already leads to the right node, so crossing a support only swaps one of them.
        int first = a.equals(links[1].target) || (b != null && b.equals(links[0].target)) ? 1 : 0;
        links[first].update(level, a, resistanceA);
        links[1 - first].update(level, b, resistanceB);
    }

    public void disconnect(Level level) {
        for (Link link : links)
            link.remove(level);
        current = 0;
    }

    public boolean isConnected() {
        return links[0].wire != null || links[1].wire != null;
    }

    /** Current flowing from the grid into the moving block as of the last solved tick, in amperes. */
    public double current() {
        return current;
    }

    private class Link {
        private IWireEndpoint target;
        private ElectricWire wire;

        void update(Level level, @Nullable IWireEndpoint endpoint, float resistance) {
            if (endpoint == null) {
                remove(level);
                return;
            }
            if (wire != null && endpoint.equals(target) && isLive(level)) {
                if (Math.abs(wire.getResistance() - resistance) > wire.getResistance() * RESISTANCE_STEP)
                    wire.setResistance(resistance);
                return;
            }
            remove(level);
            if (self.getNode(level) == null || endpoint.getNode(level) == null)
                return;
            wire = GlobalElectricNetworks.makeSimpleConnection(level, endpoint, self, resistance);
            target = wire == null ? null : endpoint;
        }

        /** Nodes are replaced when chunks load or a block is rebuilt, which leaves the old wire leading nowhere. */
        private boolean isLive(Level level) {
            return wire.getNetwork() != null
                    && wire.getNode1() == target.getNode(level)
                    && wire.getNode2() == self.getNode(level);
        }

        void remove(Level level) {
            if (wire != null) {
                var network = wire.getNetwork();
                wire.remove();
                // The two sides may no longer belong to the same circuit.
                GlobalElectricNetworks.getWorldNetworks(level).scheduleIslandDiscovery(network);
            }
            wire = null;
            target = null;
        }

        double current() {
            return wire == null ? 0 : wire.current();
        }
    }
}
