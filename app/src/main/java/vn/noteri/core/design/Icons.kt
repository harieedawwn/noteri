package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** One icon family (Lucide-like): 24dp grid, 1.8 stroke, round caps. Tint with Icon(tint = ...). */
object NoteriIcons {
    private fun icon(name: String, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        for (d in paths) {
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Gear = icon(
        "gear",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0z",
    )
    val Search = icon("search", "m21 21-4.3-4.3", "M19 11a8 8 0 1 1-16 0 8 8 0 0 1 16 0z")
    val Plus = icon("plus", "M5 12h14M12 5v14")
    val Back = icon("back", "m15 18-6-6 6-6")
    val Chevron = icon("chevron", "m9 18 6-6-6-6")
    val More = icon("more", "M12 12h.01M19 12h.01M5 12h.01")
    val Library = icon("library", "m16 6 4 14M12 6v14M8 8v12M4 4v16")
    val Calendar = icon(
        "calendar",
        "M8 2v4M16 2v4M3 10h18",
        "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
    )
    val Pen = icon("pen", "M12 20h9", "M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4z")
    val Highlighter = icon(
        "highlighter",
        "m9 11-6 6v3h9l3-3",
        "m22 12-4.6 4.6a2 2 0 0 1-2.8 0l-5.2-5.2a2 2 0 0 1 0-2.8L14 4",
    )
    val Eraser = icon(
        "eraser",
        "m7 21-4.3-4.3c-1-1-1-2.5 0-3.4l9.6-9.6c1-1 2.5-1 3.4 0l5.6 5.6c1 1 1 2.5 0 3.4L13 21",
        "M22 21H7",
        "m5 11 9 9",
    )
    val Lasso = icon(
        "lasso",
        "M7 22a5 5 0 0 1-2-4",
        "M3.3 14A6.8 6.8 0 0 1 2 10c0-4.4 4.5-8 10-8s10 3.6 10 8-4.5 8-10 8a12 12 0 0 1-5-1",
        "M7 18a2 2 0 1 1-4 0 2 2 0 0 1 4 0z",
    )
    val Text = icon("text", "M4 7V4h16v3M9 20h6M12 4v16")
    val Image = icon(
        "image",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        "M11 9a2 2 0 1 1-4 0 2 2 0 0 1 4 0z",
        "m21 15-3.1-3.1a2 2 0 0 0-2.8 0L6 21",
    )
    val Mic = icon(
        "mic",
        "M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3z",
        "M19 10v2a7 7 0 0 1-14 0v-2M12 19v3",
    )
    val Folder = icon("folder", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2z")
    val File = icon("file", "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7z", "M14 2v4a2 2 0 0 0 2 2h4")
    val Note = icon("note", "M15.5 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V8.5z", "M15 3v6h6")
    val Copy = icon("copy", "M8 8h12v12H8z", "M4 16V4h12")
    val Move = icon("move", "M5 12h14M13 6l6 6-6 6")
    val Trash = icon("trash", "M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
    val Palette = icon("palette", "M12 22a10 10 0 1 1 10-10c0 3-2 4-4 4h-2a2 2 0 0 0-1 3.7c.6.5.4 2.3-3 2.3z")
    val Pin = icon("pin", "M12 17v5M9 10.8V6l-1-2h8l-1 2v4.8l3 3.2H6z")
    val Archive = icon("archive", "M3 4h18v4H3zM5 8v12h14V8M10 12h4")
    val Check = icon("check", "M20 6 9 17l-5-5")
    val Close = icon("close", "M18 6 6 18M6 6l12 12")
    val Bell = icon("bell", "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9", "M10.3 21a1.94 1.94 0 0 0 3.4 0")
    val Marker = icon("marker", "M15 3.5 20.5 9 11 18.5H5.5V13z", "M13 5.5l5.5 5.5", "M4 21h16")
    val Undo = icon("undo", "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 0 11H11")
    val Redo = icon("redo", "m15 14 5-5-5-5", "M20 9H9.5a5.5 5.5 0 0 0 0 11H13")

    // Editor object tools (P07)
    val Shapes = icon("shapes", "M8.3 3.5 3 13h10.6z", "M14 14h7v7h-7z", "M20 7.5a3.5 3.5 0 1 1-7 0 3.5 3.5 0 0 1 7 0z")
    val Line = icon("line", "M5 19 19 5")
    val Ellipse = icon("ellipse", "M21 12c0 3.3-4 6-9 6s-9-2.7-9-6 4-6 9-6 9 2.7 9 6z")
    val Rect = icon("rect", "M4 6h16v12H4z")
    val Triangle = icon("triangle", "M12 4 3 19h18z")
    val Arrow = icon("arrow", "M5 19 19 5M10 5h9v9")
    val CurveArrow = icon("curvearrow", "M5 19c2-9 7-12 14-12M15 3l4 4-4 4")
    val Cursor = icon("cursor", "M4 3l7 17 2.5-7.5L21 10z")
    val Sticky = icon("sticky", "M5 3h14a2 2 0 0 1 2 2v9l-7 7H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M14 21v-5a2 2 0 0 1 2-2h5")
    val Mind = icon("mind", "M3 10h5v4H3zM16 4h5v4h-5zM16 16h5v4h-5zM8 12h3c3 0 2-6 5-6M11 12c3 0 2 6 5 6")
    val Lock = icon("lock", "M5 11h14v10H5z", "M8 11V7a4 4 0 0 1 8 0v4")
    val Unlock = icon("unlock", "M5 11h14v10H5z", "M8 11V7a4 4 0 0 1 7.5-2")
    val Flip = icon("flip", "M12 3v18", "M8 7 3 17h5z", "M16 7l5 10h-5z")
    val Crop = icon("crop", "M6 2v14a2 2 0 0 0 2 2h14", "M18 22V8a2 2 0 0 0-2-2H2")
    val Edit = icon("edit", "M12 20h9", "M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4z")
    val Tidy = icon("tidy", "M4 6h10M4 12h16M4 18h10")
    val Camera = icon("camera", "M3 8h4l2-3h6l2 3h4v12H3z", "M16 13a4 4 0 1 1-8 0 4 4 0 0 1 8 0z")
    val Photos = icon("photos", "M4 6h16v14H4z", "M8 10.5a1.5 1.5 0 1 1-3 0 1.5 1.5 0 0 1 3 0z", "m20 16-4-4-9 8")
    val Branch = icon("branch", "M12 5v14M5 12h14")

    // P11 parity
    val ArrowUp = icon("arrowup", "M12 19V5M5 12l7-7 7 7")
    val ArrowDown = icon("arrowdown", "M12 5v14M19 12l-7 7-7-7")
    val Drop = icon("drop", "M12 22a7 7 0 0 0 7-7c0-2-1-3.9-3-5.5s-3.5-4-4-6.5c-.5 2.5-2 4.9-4 6.5C6 11.1 5 13 5 15a7 7 0 0 0 7 7z")
    val Group = icon("group", "M3 3h12v12H3z", "M9 9h12v12H9z")
    val TextBigger = icon("textbigger", "M3 20 8 6l5 14M4.5 15h7M17 5v6M14 8h6")
    val TextSmaller = icon("textsmaller", "M3 20 8 6l5 14M4.5 15h7M14 8h6")
    val Fit = icon("fit", "M8 3H5a2 2 0 0 0-2 2v3M21 8V5a2 2 0 0 0-2-2h-3M3 16v3a2 2 0 0 0 2 2h3M16 21h3a2 2 0 0 0 2-2v-3")
    val Play = icon("play", "M7 4l13 8-13 8z")
    val Pause = icon("pause", "M8 4v16M16 4v16")
    val Book = icon("book", "M4 19.5A2.5 2.5 0 0 1 6.5 17H20", "M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z")
    val Star = icon("star", "m12 2 3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z")
    val Heart = icon("heart", "M19 14c1.5-1.5 3-3.2 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.8 0-3 .5-4.5 2-1.5-1.5-2.7-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4 3 5.5l7 7z")
    val Home = icon("home", "m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 22V12h6v10")
    val Bookmark = icon("bookmark", "M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z")
    val Straight = icon("straight", "M4 20 20 4")
    val Curved = icon("curved", "M4 20C6 8 14 6 20 4")
    val Elbow = icon("elbow", "M4 20h8V4h8")
    val Crosshair = icon("crosshair", "M19 12a7 7 0 1 1-14 0 7 7 0 0 1 14 0z", "M12 2v4M12 18v4M2 12h4M18 12h4")
    val Moon = icon("moon", "M12 3a9 9 0 1 0 9 9c0-.7-.1-1.3-.2-2A6 6 0 0 1 12 3z")
    val Grid4 = icon("grid4", "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z")
    val Download = icon("download", "M12 3v12M7 10l5 5 5-5M5 20h14")
    val Heading = icon("heading", "M6 4v16M18 4v16M6 12h12")
    val Bold = icon("bold", "M7 4h6.5a4 4 0 0 1 0 8H7zM7 12h7.5a4 4 0 0 1 0 8H7z")
    val List = icon("list", "M9 6h12M9 12h12M9 18h12M4 6h.01M4 12h.01M4 18h.01")
    val CheckBox = icon("checkbox", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "m8 12 3 3 5-6")
    val Tape = icon("tape", "M2.5 8.5h19v7h-19z", "m7 15.5 3-7M12 15.5l3-7M5 4.5h11M5 19.5h14")
    val Eye = icon("eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    val EyeOff = icon("eyeoff", "M10.7 5.1A10 10 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-2.6 3.5M6.6 6.6A17 17 0 0 0 2 12s3.5 7 10 7a10 10 0 0 0 5.4-1.6", "M9.9 9.9a3 3 0 0 0 4.2 4.2M3 3l18 18")
    val Info = icon("info", "M12 8v5M12 16h.01M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0z")
}
