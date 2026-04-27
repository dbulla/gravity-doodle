package com.nurflugel.gravitydoodle

import java.awt.*
import java.awt.Color.black
import java.awt.RenderingHints.KEY_ANTIALIASING
import java.awt.RenderingHints.VALUE_ANTIALIAS_ON
import java.awt.event.MouseEvent
import java.awt.event.MouseListener
import java.awt.event.MouseMotionListener
import java.awt.geom.GeneralPath
import java.awt.print.PageFormat
import java.awt.print.Printable
import java.awt.print.PrinterException
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import javax.swing.JPanel
import javax.swing.SwingWorker
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class DoodlePanel(val theFrame: GravityDoodle, val controlPanel: ControlPanel, val settings: Settings) : JPanel(true), MouseListener, MouseMotionListener, Printable {
    private var doodleWidth = 0
    private var doodleHeight = 0
    private var numPointsPerSide: Int = settings.initialRaysValue
    private var sides: List<Side> = listOf()
    private var locusList: MutableList<Locus> = mutableListOf()
    private var selectedLocus: Locus? = null
    private lateinit var worker: SwingWorker<String, Any>
    private val epsilon = 1.0
//    private val epsilon = 0
    var isWandering = false  // if true, animation will occur

    private val rand = Random(Clock.System.now().toEpochMilliseconds())

    companion object {
        private const val LOCUS_POINT_RADIUS: Int = 10
        private const val MIN_LOCUS_DISTANCE: Int = 25
        const val X_OFFSET = 0 // no border offset
        const val Y_OFFSET = 0
    }

    fun initialize() {
        addMouseListener(this)
        addMouseMotionListener(this)
        setFocusable(true)
    }

    val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()

    /**
     * Starts a background process responsible for updating and managing
     * the positions and interactions of planetary objects within the doodle panel.
     *
     * The method uses a `SwingWorker` to execute calculations and UI updates
     * asynchronously. It handles the following logic:
     *
     * - Calculates interactions such as gravitational effects between planets if enabled.
     * - Updates the positions of the objects over time, considering velocity and time delta.
     * - Optionally bounces the planets off the bounds of the panel if specified in the settings.
     * - Removes objects that move outside the bounds of the panel if bounce behavior is not enabled.
     * - Continuously repaints the display to reflect the updated object positions.
     *
     * This process continues while the wandering flag (`isWandering`) is enabled.
     *
     * Handles exceptions gracefully and ensures proper execution and termination of the worker.
     */
    fun wander() {
        println("Wandering...")
        worker = object : SwingWorker<String, Any>() {
            override fun doInBackground(): String {
                println("Starting doInBackground")
                try {
                    scheduler.scheduleAtFixedRate(
                        { repaint() },
                        0L,
                        1000L / 30,
                        TimeUnit.MILLISECONDS
                    )

//                    val start = Clock.System.now()

//                    var count = 0
                    while (isWandering) {
                        if (locusList.isNotEmpty()) {
                            // Create a synchronized copy for iteration
//                            val locusListCopy = synchronized(locusList) {
                            val locusListCopy =
                                locusList.toList()


                            val locusRange: IntRange = when {
                                settings.planetsInteractWithEachOther -> locusListCopy.indices
                                else                                  -> IntRange(0, 0)
                            }

                            // Calculate interactions using the copy
                            for (i in locusRange) {
                                for (j in i + 1..<locusListCopy.size) {
                                    calculateInteractions(i, j)
                                }
                            }

                            // Update positions
//                            synchronized(locusList) {
                                try {
                                    locusList.forEachIndexed { i, locus ->
                                        if (i > 0 || !settings.firstPointIsSun) {
                                            locus.updatePosition(settings.dt)
                                            if (settings.planetsBounce) {
                                                locus.bounce(doodleWidth, doodleHeight)
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                }
//                            }

                            // Remove points outside the screen
                            if (!settings.planetsBounce) {
//                                synchronized(locusList) {
                                    locusList = locusList
                                        .filter {
                                            (it.x > 0) && (it.x < doodleWidth) &&
                                            (it.y > 0) && (it.y < doodleHeight)
                                        }
                                        .toMutableList()
                                }
//                            }
                        }
//                        repaint()
//                        count++
                    }
//                    val end = Clock.System.now()
//                    val duration: Duration = end - start
//                    println("Processed " + count + " frames in " + duration.inWholeMilliseconds + " ms = " + (count.toDouble() / duration.inWholeMilliseconds.toDouble()) + " frame/ms")
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                return "Success"
            }
        }
        worker.execute()
    }


    private fun calculateInteractions(j: Int, k: Int) {
        try {
            val p1 = locusList[j]
            val p2 = locusList[k]

            val deltaX = p2.x - p1.x
            val deltaY = p2.y - p1.y
            var distSq = deltaX * deltaX + deltaY * deltaY
            if (distSq < .1) distSq = .1
            val softenedDistanceSquared = distSq //+ epsilon
            val force = settings.G * p1.mass * p2.mass / softenedDistanceSquared

            //todo epsilon is the softening parameter - use sqrt(distSq + e2)
            val fx = force * deltaX / sqrt(softenedDistanceSquared + epsilon)
            val fy = force * deltaY / sqrt(softenedDistanceSquared + epsilon)

            p1.applyForce(fx, fy)
            p2.applyForce(-fx, -fy)
        } catch (e: Exception) {
            //            TODO("Not yet implemented")
        }
    }

    private fun drawInnerStuffForLocus(graphics2D: Graphics2D, locus: Locus) {
        val numPoints = points.size
        val hintsMap: MutableMap<RenderingHints.Key, Any> = mutableMapOf()

        hintsMap[KEY_ANTIALIASING] = VALUE_ANTIALIAS_ON
        graphics2D.addRenderingHints(hintsMap)
        (0 until numPoints step 2).forEach {
            val path = GeneralPath()
            path.moveTo(locus.x, locus.y)

            var point = points[it]
            path.lineTo(point.x, point.y)

            point = when (it) {
                numPoints - 1 -> points[0]
                else          -> points[it + 1]
            }

            path.lineTo(point.x, point.y)
            path.closePath()
            graphics2D.setXORMode(background)
            graphics2D.fill(path)
        }
    }

    private val points: Array<Point>
        get() {
            return sides
                .map { it.points }
                .map { it.toList() }
                .flatten()
                .toTypedArray<Point>()
        }

    /** Invoked when the mouse button has been clicked (pressed and released) on a component.  */
    override fun mouseClicked(e: MouseEvent) {
        //        println("e = ${e}")
        // check to see if full-screen mode is requested
        when {
            e.isMetaDown    -> theFrame.invertControlPanelVisibility() // use the OS full-screen mechanism
            e.isAltDown     -> toggleWandering()
            e.isControlDown -> clear()
            e.isShiftDown   -> removeClosetPoint(e)
            else            -> {
                if (controlPanel.isAddLocusMode) {
                    println("adding point")
                    val point = e.point
                    addPlanet(point.getX(), point.getY())
                    initializePoints()
                }
                }
            }
        repaint()
        }

    private fun removeClosetPoint(e: MouseEvent) {
        val locusPoint = determineSelectedLocusPoint(e.x, e.y)
        locusPoint?.let { locusList.remove(it) }
        repaint()
    }

    fun toggleWandering() {
        isWandering = !isWandering
        controlPanel.setWandering(isWandering)
    }

    private fun addPlanet(x: Double, y: Double) {
        val newLocus = when (locusList.isEmpty() && settings.firstPointIsSun) {
            true -> Locus(x, y, 0.0, 0.0, settings.getStellarMass(), settings.dt)
            else -> {
                val vX = (rand.nextDouble(-1.0, 1.0)) * (rand.nextDouble(2.0, 21.0))
                val vY = (rand.nextDouble(-1.0, 1.0)) * (rand.nextDouble(2.0, 21.0))
                Locus(x, y, vX, vY, settings.getPlanetaryMass(), settings.dt)
            }
        }
        locusList.add(newLocus)
    }

    fun setNumPoints(numPointsPerSide: Int) {
        this.numPointsPerSide = numPointsPerSide
        initializePoints()
        repaint()
    }

    fun clear() {
        locusList.clear()
        repaint()
    }

    override fun mouseDragged(e: MouseEvent) {
            val x = e.x
            val y = e.y
        selectedLocus = determineSelectedLocusPoint(x, y)
                selectedLocus?.setLocation(x.toDouble(), y.toDouble())
                repaint()
    }

    /** determines the closest point to the mouse cursor */
    /** determines the closest point to the mouse cursor */
    private fun determineSelectedLocusPoint(x: Int, y: Int): Locus? {
        if (locusList.isEmpty()) return null

        var closestLocus = locusList[0]
        var minDistance = Double.MAX_VALUE

        for (locusPoint in locusList) {
                val deltaX = (locusPoint.x - x)
                val deltaY = (locusPoint.y - y)
            val distance = (deltaX * deltaX) + (deltaY * deltaY)

            if (distance < minDistance) {
                minDistance = distance
                closestLocus = locusPoint
                }
            }

        return closestLocus
    }


    override fun mouseMoved(e: MouseEvent) {}
    private fun drawLocusPoint(graphics2D: Graphics2D, locus: Locus, index: Int) {
        graphics2D.setPaintMode()

        val oldColor = graphics2D.color
        var radius: Int

        when {
            index == 0 && settings.firstPointIsSun -> {
                graphics2D.color = Color.orange
                radius = LOCUS_POINT_RADIUS * 2
            }

            else                                   -> {
                graphics2D.color = black
                radius = LOCUS_POINT_RADIUS
            }
        }
        graphics2D.fillArc(
            (locus.x - (radius / 2.0)).toInt(),
            (locus.y - (radius / 2.0)).toInt(),
            radius,
            radius,
            0,
            360
        )
        graphics2D.color = oldColor
    }

    /** Create the points around the perimeter of the drawing that the rays will connect to */
    private fun initializePoints() {
        val useFrameBorder = controlPanel.frameBorderButton.isSelected
        sides = when {
            useFrameBorder -> listOf(
                Side(Point(X_OFFSET, Y_OFFSET), Point(X_OFFSET + doodleWidth, Y_OFFSET), numPointsPerSide),
                Side(Point(X_OFFSET + doodleWidth, Y_OFFSET), Point(X_OFFSET + doodleWidth, Y_OFFSET + doodleHeight), numPointsPerSide),
                Side(Point(X_OFFSET + doodleWidth, Y_OFFSET + doodleHeight), Point(X_OFFSET, Y_OFFSET + doodleHeight), numPointsPerSide),
                Side(Point(X_OFFSET, Y_OFFSET + doodleHeight), Point(X_OFFSET, Y_OFFSET), numPointsPerSide)
            )

            else           -> listOf(CircularSide(doodleWidth * 2000.0, Point(doodleWidth / 2.0, doodleHeight / 2.0), numPointsPerSide))
        }
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        val graphics2D = g as Graphics2D
        doodleWidth = width - (2 * X_OFFSET)
        doodleHeight = height - (2 * Y_OFFSET)

        // draw the background
        drawBounds(graphics2D)

        // Draw the "rays"
        if (settings.drawRays)
            locusList.forEach { locus ->
                try {
                    drawInnerStuffForLocus(graphics2D, locus)
                } catch (e: Exception) {
                    println("1e = ${e.printStackTrace()}")
                }
            }

        // do this last so the XOR stuff doesn't make it look weird
        (0..<locusList.size).forEach {
            try {
                drawLocusPoint(graphics2D, locusList[it], it)
            } catch (e: Exception) {
                println("e2 = ${e.printStackTrace()}")
            }
        }

        drawBorder(graphics2D)
    }

    private fun drawBorder(graphics2D: Graphics2D) {
        graphics2D.setPaintMode()
        graphics2D.color = foreground

        var rectangle = Rectangle(0, 0, doodleWidth + (2 * X_OFFSET), Y_OFFSET)
        graphics2D.fill(rectangle)

        rectangle = Rectangle(doodleWidth + X_OFFSET, Y_OFFSET, X_OFFSET, doodleHeight)
        graphics2D.fill(rectangle)

        rectangle = Rectangle(0, doodleHeight + Y_OFFSET, doodleWidth + (2 * X_OFFSET), Y_OFFSET)
        graphics2D.fill(rectangle)

        rectangle = Rectangle(0, Y_OFFSET, X_OFFSET, doodleHeight)
        graphics2D.fill(rectangle)
    }

    @Suppress("DuplicatedCode")
    private fun drawBounds(graphics2D: Graphics2D): Graphics2D {
        var rectangle = Rectangle(0, 0, doodleWidth + (2 * X_OFFSET), doodleHeight + (2 * Y_OFFSET))

        graphics2D.fill(rectangle)

        rectangle = Rectangle(X_OFFSET, Y_OFFSET, doodleWidth, doodleHeight)

        graphics2D.color = getBackground()
        graphics2D.fill(rectangle)
        graphics2D.color = foreground
        graphics2D.draw(rectangle)

        return graphics2D
    }

    override fun getBackground(): Color {
        // actually needed because of JPanel's invocation before the class is fully instantiated
        @Suppress("UNNECESSARY_SAFE_CALL")
        return settings?.rayColor ?: Color(150, 0, 0)
    }

    fun refresh() {
        initializePoints()
        invalidate()
        repaint()
    }

    @Throws(PrinterException::class)
    override fun print(g: Graphics, pf: PageFormat, pi: Int): Int {
        if (pi >= 1) {
            return Printable.NO_SUCH_PAGE
        }

        paint(g)

        return Printable.PAGE_EXISTS
    }

    fun stopWorker() {
        worker.cancel(true)
    }

    override fun mouseEntered(e: MouseEvent) {}
    override fun mouseExited(e: MouseEvent) {}
    override fun mousePressed(e: MouseEvent) {}
    override fun mouseReleased(e: MouseEvent) {}

}