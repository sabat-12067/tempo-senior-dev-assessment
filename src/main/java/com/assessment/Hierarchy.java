import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * A {@code Hierarchy} stores an arbitrary <i>forest</i> (an ordered collection of ordered trees)
 * as an array of node IDs in the order of DFS traversal, combined with a parallel array of node depths.
 *
 * <p>Parent-child relationships are identified by the position in the array and the associated depth.
 * Each tree root has depth 0, its children have depth 1 and follow it in the array, their children have depth 2 and follow them, etc.
 *
 * <p>Example:
 * <pre>
 * nodeIds: 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
 * depths:  0, 1, 2, 3, 1, 0, 1, 0, 1, 1, 2
 * </pre>
 *
 * <p>the forest can be visualized as follows:
 * <pre>
 * 1
 * - 2
 * - - 3
 * - - - 4
 * - 5
 * 6
 * - 7
 * 8
 * - 9
 * - 10
 * - - 11
 * </pre>
 * 1 is a parent of 2 and 5, 2 is a parent of 3, etc. Note that depth is equal to the number of hyphens for each node.
 *
 * <p>Invariants on the depths array:
 * <ul>
 *   <li>Depth of the first element is 0.</li>
 *   <li>If the depth of a node is {@code D}, the depth of the next node in the array can be:
 *     <ul>
 *       <li>{@code D + 1} if the next node is a child of this node;</li>
 *       <li>{@code D} if the next node is a sibling of this node;</li>
 *       <li>{@code d < D} - in this case the next node is not related to this node.</li>
 *     </ul>
 *   </li>
 * </ul>
 */
public interface Hierarchy {
    /** The number of nodes in the hierarchy. */
    int size();

    /**
     * Returns the unique ID of the node identified by the hierarchy index. The depth for this node will be {@code depth(index)}.
     * @param index must be non-negative and less than {@link #size()}
     */
    int nodeId(int index);

    /**
     * Returns the depth of the node identified by the hierarchy index. The unique ID for this node will be {@code nodeId(index)}.
     * @param index must be non-negative and less than {@link #size()}
     */
    int depth(int index);

    default String formatString() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(nodeId(i)).append(":").append(depth(i));
        }
        sb.append("]");
        return sb.toString();
    }
}

/**
 * A node is present in the filtered hierarchy iff its node ID passes the predicate and all of its ancestors pass it as well.
 */
class HierarchyFilter {
    /**
     * Returns a new hierarchy containing only nodes whose ID passes the predicate and whose
     * entire ancestor chain (in the original hierarchy) also passes the predicate.
     * DFS order and depth structure are preserved.
     *
     * @param hierarchy the source hierarchy (not modified)
     * @param nodeIdPredicate predicate applied to node IDs; a node is kept only if it and all its ancestors pass
     * @return a new Hierarchy instance
     */
    public static Hierarchy filter(Hierarchy hierarchy, IntPredicate nodeIdPredicate) {
        if (hierarchy == null || hierarchy.size() == 0) {
            return new ArrayBasedHierarchy(new int[0], new int[0]);
        }

        // For each depth level, track the last node ID seen at that depth in DFS order.
        // That node is the ancestor at that level for the current node.
        List<Integer> lastSeenNodeIdAtDepth = new ArrayList<>();
        List<Integer> outIds = new ArrayList<>();
        List<Integer> outDepths = new ArrayList<>();

        for (int i = 0; i < hierarchy.size(); i++) {
            int nodeId = hierarchy.nodeId(i);
            int d = hierarchy.depth(i);

            // Ensure we have a slot for this depth
            while (lastSeenNodeIdAtDepth.size() <= d) {
                lastSeenNodeIdAtDepth.add(null);
            }

            // Check all ancestors (depths 0 .. d-1) pass the predicate
            boolean allAncestorsPass = true;
            for (int depth = 0; depth < d && allAncestorsPass; depth++) {
                Integer ancestorId = lastSeenNodeIdAtDepth.get(depth);
                if (ancestorId == null || !nodeIdPredicate.test(ancestorId)) {
                    allAncestorsPass = false;
                }
            }

            if (!allAncestorsPass || !nodeIdPredicate.test(nodeId)) {
                // Update ancestor path for descendants: this node is still the "last seen" at depth d
                lastSeenNodeIdAtDepth.set(d, nodeId);
                continue;
            }

            outIds.add(nodeId);
            outDepths.add(d);
            lastSeenNodeIdAtDepth.set(d, nodeId);
        }

        return new ArrayBasedHierarchy(
                outIds.stream().mapToInt(Integer::intValue).toArray(),
                outDepths.stream().mapToInt(Integer::intValue).toArray()
        );
    }
}

class ArrayBasedHierarchy implements Hierarchy {
    private final int[] nodeIds;
    private final int[] depths;

    public ArrayBasedHierarchy(int[] nodeIds, int[] depths) {
        if (nodeIds == null || depths == null || nodeIds.length != depths.length) {
            throw new IllegalArgumentException("nodeIds and depths must be non-null and same length");
        }
        this.nodeIds = nodeIds.clone();
        this.depths = depths.clone();
    }

    @Override
    public int size() {
        return depths.length;
    }

    @Override
    public int nodeId(int index) {
        return nodeIds[index];
    }

    @Override
    public int depth(int index) {
        return depths[index];
    }
}
