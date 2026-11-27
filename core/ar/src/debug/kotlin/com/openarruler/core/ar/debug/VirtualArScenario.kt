package com.openarruler.core.ar.debug

import com.openarruler.core.domain.Vector3D

/**
 * Identifiers for built-in manual verification scenarios in the Virtual AR Driver.
 */
enum class VirtualArScenarioId {
    TWO_POINT_HORIZONTAL,
    POLYLINE_L_SHAPE,
    VERTICAL_WALL,
}

/**
 * Single camera waypoint within a [VirtualArScenario].
 */
data class VirtualArScenarioWaypoint(
    val cameraPose: VirtualCameraPose,
    val expectedTarget: Vector3D,
)

/**
 * Preset virtual environment and camera waypoints for verifying Measurement flows without hardware.
 */
data class VirtualArScenario(
    val id: VirtualArScenarioId,
    val planes: List<VirtualPlane>,
    val waypoints: List<VirtualArScenarioWaypoint>,
) {
    init {
        require(planes.isNotEmpty()) { "Scenario must define at least one VirtualPlane" }
        require(waypoints.isNotEmpty()) { "Scenario must define at least one waypoint" }
    }

    companion object {
        fun forId(id: VirtualArScenarioId): VirtualArScenario = when (id) {
            VirtualArScenarioId.TWO_POINT_HORIZONTAL -> twoPointHorizontal()
            VirtualArScenarioId.POLYLINE_L_SHAPE -> polylineLShape()
            VirtualArScenarioId.VERTICAL_WALL -> verticalWall()
        }

        private fun twoPointHorizontal(): VirtualArScenario {
            val plane = VirtualPlane.horizontal(
                id = "scenario-horizontal-plane",
                center = Vector3D(0.25f, 0f, -1.2f),
                halfWidth = 2.0f,
                halfExtent = 2.0f,
            )
            val p1 = Vector3D(0.0f, 0.0f, -1.2f)
            val p2 = Vector3D(0.5f, 0.0f, -1.2f)
            return VirtualArScenario(
                id = VirtualArScenarioId.TWO_POINT_HORIZONTAL,
                planes = listOf(plane),
                waypoints = listOf(
                    waypoint(cameraPosition = Vector3D(0.0f, 1.2f, 0.0f), target = p1),
                    waypoint(cameraPosition = Vector3D(0.5f, 1.2f, 0.0f), target = p2),
                ),
            )
        }

        private fun polylineLShape(): VirtualArScenario {
            val plane = VirtualPlane.horizontal(
                id = "scenario-polyline-plane",
                center = Vector3D(0.3f, 0f, -1.4f),
                halfWidth = 2.0f,
                halfExtent = 2.0f,
            )
            val p1 = Vector3D(0.0f, 0.0f, -1.2f)
            val p2 = Vector3D(0.6f, 0.0f, -1.2f)
            val p3 = Vector3D(0.6f, 0.0f, -1.6f)
            return VirtualArScenario(
                id = VirtualArScenarioId.POLYLINE_L_SHAPE,
                planes = listOf(plane),
                waypoints = listOf(
                    waypoint(cameraPosition = Vector3D(0.0f, 1.2f, 0.0f), target = p1),
                    waypoint(cameraPosition = Vector3D(0.6f, 1.2f, 0.0f), target = p2),
                    waypoint(cameraPosition = Vector3D(0.6f, 1.2f, -0.4f), target = p3),
                ),
            )
        }

        private fun verticalWall(): VirtualArScenario {
            val plane = VirtualPlane.vertical(
                id = "scenario-vertical-wall",
                center = Vector3D(0f, 1.2f, -1.5f),
                halfWidth = 2.0f,
                halfExtent = 1.5f,
            )
            val p1 = Vector3D(-0.4f, 1.2f, -1.5f)
            val p2 = Vector3D(0.4f, 1.2f, -1.5f)
            return VirtualArScenario(
                id = VirtualArScenarioId.VERTICAL_WALL,
                planes = listOf(plane),
                waypoints = listOf(
                    waypoint(cameraPosition = Vector3D(-0.4f, 1.2f, 0.0f), target = p1),
                    waypoint(cameraPosition = Vector3D(0.4f, 1.2f, 0.0f), target = p2),
                ),
            )
        }

        private fun waypoint(cameraPosition: Vector3D, target: Vector3D): VirtualArScenarioWaypoint =
            VirtualArScenarioWaypoint(
                cameraPose = VirtualCameraPose.lookingAt(cameraPosition, target),
                expectedTarget = target,
            )
    }
}
