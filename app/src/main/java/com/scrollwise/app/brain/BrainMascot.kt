package com.scrollwise.app.brain

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun BrainMascot(state: BrainState, modifier: Modifier = Modifier.size(150.dp)) {
    val brain = when(state) {
        BrainState.HEALTHY -> Color(0xFFFF9FB8)
        BrainState.TIRED -> Color(0xFFFF8E9E)
        BrainState.STRESSED -> Color(0xFFFF7C7C)
        BrainState.FRIED -> Color(0xFFEF6A5B)
        BrainState.DESTROYED -> Color(0xFFB44D4D)
    }
    Canvas(modifier) {
        val cx=size.width/2; val cy=size.height/2
        drawOval(brain, topLeft=Offset(size.width*.18f,size.height*.22f), size=androidx.compose.ui.geometry.Size(size.width*.64f,size.height*.56f))
        drawCircle(brain,size.width*.15f,Offset(cx-size.width*.2f,cy-size.height*.15f))
        drawCircle(brain,size.width*.15f,Offset(cx+size.width*.2f,cy-size.height*.15f))
        val ink=Color(0xFF202124)
        drawCircle(ink,size.width*.025f,Offset(cx-size.width*.11f,cy-size.height*.04f))
        drawCircle(ink,size.width*.025f,Offset(cx+size.width*.11f,cy-size.height*.04f))
        if (state.ordinal < BrainState.FRIED.ordinal) {
            drawArc(ink,20f,140f,false,topLeft=Offset(cx-size.width*.11f,cy+size.height*.05f),size=androidx.compose.ui.geometry.Size(size.width*.22f,size.height*.12f),style=Stroke(size.width*.018f))
        } else drawLine(ink,Offset(cx-size.width*.08f,cy+size.height*.12f),Offset(cx+size.width*.08f,cy+size.height*.12f),strokeWidth=size.width*.018f)
        if (state.ordinal >= BrainState.STRESSED.ordinal) {
            val crack=Path().apply { moveTo(cx,cy-size.height*.28f); lineTo(cx-size.width*.05f,cy-size.height*.12f); lineTo(cx+size.width*.02f,cy) }
            drawPath(crack,ink,style=Stroke(size.width*.014f))
        }
    }
}
