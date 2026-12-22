package com.postlain.finance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AuraLight=lightColorScheme(
    primary=Color(0xFF173F2A),onPrimary=Color(0xFFF7F8F4),
    primaryContainer=Color(0xFFDCE8DD),onPrimaryContainer=Color(0xFF10251A),
    secondary=Color(0xFF59605A),secondaryContainer=Color(0xFFE6E8E2),
    background=Color(0xFFF4F2EC),surface=Color(0xFFFBFAF6),surfaceVariant=Color(0xFFE9E6DF),
    onBackground=Color(0xFF171A18),onSurface=Color(0xFF171A18),onSurfaceVariant=Color(0xFF626761),
    error=Color(0xFFB4463D)
)
private val AuraDark=darkColorScheme(
    primary=Color(0xFFA9D1B3),onPrimary=Color(0xFF0E2015),
    primaryContainer=Color(0xFF1C3828),onPrimaryContainer=Color(0xFFDCE8DD),
    secondary=Color(0xFFB8BDB7),secondaryContainer=Color(0xFF292D29),
    background=Color(0xFF111311),surface=Color(0xFF181B18),surfaceVariant=Color(0xFF232723),
    onBackground=Color(0xFFF1F2EE),onSurface=Color(0xFFF1F2EE),onSurfaceVariant=Color(0xFFAEB4AE),
    error=Color(0xFFFFB4AB)
)
@Composable fun AuraTheme(dark:Boolean,amoled:Boolean=false,content: @Composable ()->Unit){
    val base=if(dark)AuraDark else AuraLight
    val colors=if(amoled&&dark)base.copy(background=Color.Black,surface=Color(0xFF090A09),surfaceVariant=Color(0xFF151715)) else base
    val type=Typography(
        displayLarge=TextStyle(fontSize=44.sp,lineHeight=48.sp,fontWeight=FontWeight.Medium,letterSpacing=(-1.4).sp),
        headlineLarge=TextStyle(fontSize=30.sp,lineHeight=34.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-0.7).sp),
        headlineMedium=TextStyle(fontSize=24.sp,lineHeight=29.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-0.35).sp),
        titleLarge=TextStyle(fontSize=20.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),
        bodyLarge=TextStyle(fontSize=16.sp,lineHeight=23.sp),
        bodyMedium=TextStyle(fontSize=14.sp,lineHeight=20.sp),
        labelLarge=TextStyle(fontSize=14.sp,lineHeight=18.sp,fontWeight=FontWeight.SemiBold),
        labelSmall=TextStyle(fontSize=11.sp,lineHeight=14.sp,fontWeight=FontWeight.SemiBold,letterSpacing=0.7.sp)
    )
    MaterialTheme(colorScheme=colors,typography=type,content=content)
}
data class AuraDestination(val label:String,val icon:ImageVector,val tab:Int)
@Composable fun AuraBottomBar(items:List<AuraDestination>,selectedTab:Int,onSelect:(Int)->Unit,onCreate:()->Unit){
    val haptic=LocalHapticFeedback.current
    Surface(tonalElevation=0.dp,shadowElevation=10.dp,color=MaterialTheme.colorScheme.surface.copy(alpha=.98f)){
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp).padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            items.forEachIndexed{i,item->
                if(i==2){
                    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){
                        val scale by animateFloatAsState(if(selectedTab==2)1.04f else 1f,label="createScale")
                        Surface(onClick={haptic.performHapticFeedback(HapticFeedbackType.LongPress);onCreate()},shape=CircleShape,color=MaterialTheme.colorScheme.onSurface,contentColor=MaterialTheme.colorScheme.surface,modifier=Modifier.size(48.dp).scale(scale)){
                            Box(contentAlignment=Alignment.Center){Icon(Icons.Rounded.Add,"Tạo",Modifier.size(23.dp))}
                        }
                    }
                }else{
                    val selected=selectedTab==item.tab || (item.tab==4 && selectedTab in 20..31)
                    val tint by animateColorAsState(if(selected)MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,label="navTint")
                    Column(Modifier.weight(1f).fillMaxHeight().clickable{haptic.performHapticFeedback(HapticFeedbackType.LongPress);onSelect(item.tab)}.padding(top=10.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Icon(item.icon,item.label,tint=tint,modifier=Modifier.size(22.dp))
                        Text(item.label,style=MaterialTheme.typography.labelSmall,color=tint,maxLines=1)
                        Box(Modifier.width(if(selected)16.dp else 0.dp).height(2.dp).background(tint,RoundedCornerShape(1.dp)))
                    }
                }
            }
        }
    }
}
@Composable fun AuraEyebrow(text:String)=Text(text.uppercase(),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
@Composable fun AuraSection(title:String,action:String="",onAction:()->Unit={}){
    Row(Modifier.fillMaxWidth().padding(top=8.dp),verticalAlignment=Alignment.CenterVertically){
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
        if(action.isNotEmpty())TextButton(onClick=onAction){Text(action)}
    }
}
@Composable fun AuraEmpty(title:String,detail:String,action:String="",onAction:()->Unit={}){
    Column(Modifier.fillMaxWidth().padding(vertical=28.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(title,style=MaterialTheme.typography.titleLarge)
        Text(detail,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(action.isNotEmpty())TextButton(onClick=onAction,contentPadding=PaddingValues(0.dp)){Text(action)}
    }
}

@Composable fun AuraLoading(){
    Column(Modifier.fillMaxSize().padding(top=64.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        AuraEyebrow("POSTLAIN LIFE")
        Text("Đang mở không gian của bạn…",style=MaterialTheme.typography.headlineLarge)
        repeat(3){i->Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.35f),modifier=Modifier.fillMaxWidth().height(if(i==0)120.dp else 64.dp)){}}
    }
}
