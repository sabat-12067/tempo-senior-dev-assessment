package com.assessment;

import org.junit.jupiter.api.Test;

import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class FilterTest {

    @Test
    void testFilter() {
        Hierarchy unfiltered = new ArrayBasedHierarchy(
                new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11},
                new int[]{0, 1, 2, 3, 1, 0, 1, 0, 1, 1, 2}
        );
        Hierarchy filteredActual = HierarchyFilter.filter(unfiltered, nodeId -> nodeId % 3 != 0);
        Hierarchy filteredExpected = new ArrayBasedHierarchy(
                new int[]{1, 2, 5, 8, 10, 11},
                new int[]{0, 1, 1, 0, 1, 2}
        );
        assertEquals(filteredExpected.formatString(), filteredActual.formatString());
    }

    @Test
    void emptyHierarchy_returnsEmpty() {
        Hierarchy empty = new ArrayBasedHierarchy(new int[0], new int[0]);
        Hierarchy result = HierarchyFilter.filter(empty, nodeId -> true);
        assertNotNull(result);
        assertEquals(0, result.size());
        assertEquals("[]", result.formatString());
    }

    @Test
    void singleRoot_passes_predicateKeepsIt() {
        Hierarchy single = new ArrayBasedHierarchy(new int[]{42}, new int[]{0});
        Hierarchy result = HierarchyFilter.filter(single, nodeId -> nodeId == 42);
        assertEquals("[42:0]", result.formatString());
    }

    @Test
    void singleRoot_fails_predicateRemovesIt() {
        Hierarchy single = new ArrayBasedHierarchy(new int[]{42}, new int[]{0});
        Hierarchy result = HierarchyFilter.filter(single, nodeId -> nodeId != 42);
        assertEquals(0, result.size());
        assertEquals("[]", result.formatString());
    }

    @Test
    void allPass_unchangedStructure() {
        Hierarchy h = new ArrayBasedHierarchy(
                new int[]{1, 2, 3},
                new int[]{0, 1, 2}
        );
        Hierarchy result = HierarchyFilter.filter(h, nodeId -> true);
        assertEquals("[1:0, 2:1, 3:2]", result.formatString());
    }

    @Test
    void nonePass_emptyResult() {
        Hierarchy h = new ArrayBasedHierarchy(
                new int[]{1, 2, 3},
                new int[]{0, 1, 2}
        );
        Hierarchy result = HierarchyFilter.filter(h, nodeId -> false);
        assertEquals(0, result.size());
        assertEquals("[]", result.formatString());
    }

    @Test
    void rootFails_entireTreeExcluded() {
        Hierarchy h = new ArrayBasedHierarchy(
                new int[]{1, 2, 3, 4},
                new int[]{0, 1, 2, 1}
        );
        // Exclude root 1; 2,3,4 should all be excluded as descendants
        Hierarchy result = HierarchyFilter.filter(h, nodeId -> nodeId != 1);
        assertEquals("[]", result.formatString());
    }

    @Test
    void middleNodeFails_subtreeExcluded() {
        Hierarchy h = new ArrayBasedHierarchy(
                new int[]{1, 2, 3, 4, 5},
                new int[]{0, 1, 2, 3, 1}
        );
        // Exclude node 2; 3 and 4 are under 2 so excluded; 1 and 5 kept
        Hierarchy result = HierarchyFilter.filter(h, nodeId -> nodeId != 2);
        assertEquals("[1:0, 5:1]", result.formatString());
    }

    @Test
    void multipleRoots_onlyPassingTreesKept() {
        Hierarchy h = new ArrayBasedHierarchy(
                new int[]{1, 2, 3, 4, 5, 6},
                new int[]{0, 1, 0, 1, 0, 1}
        );
        // Keep only roots 1 and 5 (and their children 2, 3 and 6)
        Hierarchy result = HierarchyFilter.filter(h, nodeId -> nodeId != 3 && nodeId != 4);
        assertEquals("[1:0, 2:1, 5:0, 6:1]", result.formatString());
    }

    @Test
    void deepChain_oneFails_restOfChainExcluded() {
        Hierarchy h = new ArrayBasedHierarchy(
                new int[]{1, 2, 3, 4, 5},
                new int[]{0, 1, 2, 3, 4}
        );
        Hierarchy result = HierarchyFilter.filter(h, nodeId -> nodeId != 3);
        // 1, 2 kept; 3,4,5 excluded
        assertEquals("[1:0, 2:1]", result.formatString());
    }

    @Test
    void siblingBranches_independentFiltering() {
        Hierarchy h = new ArrayBasedHierarchy(
                new int[]{1, 2, 3, 4, 5},
                new int[]{0, 1, 1, 1, 2}
        );
        // 1; children 2,4 pass; 3 fails; 5 is child of 4, pass
        Hierarchy result = HierarchyFilter.filter(h, nodeId -> nodeId != 3);
        assertEquals("[1:0, 2:1, 4:1, 5:2]", result.formatString());
    }
}
