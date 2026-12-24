/*
 * Material Symbols by Google
 * SPDX-License-Identifier: Apache-2.0
 * Official Material Symbols Rounded, 24px, weight 400, grade 0, fill 0.
 * Source/provenance: parts/licenses/material-symbols.md
 */
package org.lineageos.settings.thermal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R

private object ProfileSymbols {
    val default =
        ImageVector.Builder("balance", 24.dp, 24.dp, 960f, 960f)
            .apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M120,840Q103,840 91.5,828.5Q80,817 80,800Q80,783 91.5,771.5Q103,760 120,760L440,760L440,313Q414,304 395,285Q376,266 367,240L240,240L350,498Q355,509 356,520.5Q357,532 355,544Q346,590 305.5,615Q265,640 220,640Q175,640 134.5,615Q94,590 85,544Q83,532 84,520.5Q85,509 90,498L200,240L160,240Q143,240 131.5,228.5Q120,217 120,200Q120,183 131.5,171.5Q143,160 160,160L367,160Q379,125 410,102.5Q441,80 480,80Q519,80 550,102.5Q581,125 593,160L800,160Q817,160 828.5,171.5Q840,183 840,200Q840,217 828.5,228.5Q817,240 800,240L760,240L870,498Q875,509 876,520.5Q877,532 875,544Q866,590 825.5,615Q785,640 740,640Q695,640 654.5,615Q614,590 605,544Q603,532 604,520.5Q605,509 610,498L720,240L593,240Q584,266 565,285Q546,304 520,313L520,760L840,760Q857,760 868.5,771.5Q880,783 880,800Q880,817 868.5,828.5Q857,840 840,840L120,840ZM665,520L815,520L740,346L665,520ZM145,520L295,520L220,346L145,520ZM480,240Q497,240 508.5,228.5Q520,217 520,200Q520,183 508.5,171.5Q497,160 480,160Q463,160 451.5,171.5Q440,183 440,200Q440,217 451.5,228.5Q463,240 480,240Z"
                            )
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }
            .build()
    val conservative =
        ImageVector.Builder("energy_savings_leaf", 24.dp, 24.dp, 960f, 960f)
            .apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M480,720Q580,720 649,650Q718,580 720,480L720,240Q720,240 720,240Q720,240 720,240L480,240Q380,242 310,311Q240,380 240,480Q240,580 310,650Q380,720 480,720ZM433,653L617,489Q626,481 622,470Q618,459 606,457L462,443L548,324Q551,319 551.5,314.5Q552,310 548,306Q544,301 538,301.5Q532,302 527,306L344,470Q335,478 339,489Q343,500 355,502L499,516L412,635Q409,640 409,644.5Q409,649 413,653Q417,657 422.5,657Q428,657 433,653ZM480,800Q424,800 374.5,782.5Q325,765 284,733L229,788Q223,794 215.5,797Q208,800 200,800Q183,800 171.5,788.5Q160,777 160,760Q160,752 163,744.5Q166,737 172,731L227,676Q195,635 177.5,585.5Q160,536 160,480Q160,346 253,253Q346,160 480,160L720,160Q753,160 776.5,183.5Q800,207 800,240L800,480Q800,614 707,707Q614,800 480,800ZM480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480Q480,480 480,480L480,480Q480,480 480,480Q480,480 480,480L480,480Q480,480 480,480Q480,480 480,480Z"
                            )
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }
            .build()
    val dialer =
        ImageVector.Builder("call", 24.dp, 24.dp, 960f, 960f)
            .apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M798,840Q673,840 551,785.5Q429,731 329,631Q229,531 174.5,409Q120,287 120,162Q120,144 132,132Q144,120 162,120L324,120Q338,120 349,129.5Q360,139 362,152L388,292Q390,308 387,319Q384,330 376,338L279,436Q299,473 326.5,507.5Q354,542 387,574Q418,605 452,631.5Q486,658 524,680L618,586Q627,577 641.5,572.5Q656,568 670,570L808,598Q822,602 831,612.5Q840,623 840,636L840,798Q840,816 828,828Q816,840 798,840ZM241,360L307,294Q307,294 307,294Q307,294 307,294L290,200Q290,200 290,200Q290,200 290,200L201,200Q201,200 201,200Q201,200 201,200Q206,241 215,281Q224,321 241,360ZM599,718Q638,735 678.5,745Q719,755 760,758Q760,758 760,758Q760,758 760,758L760,670Q760,670 760,670Q760,670 760,670L666,651Q666,651 666,651Q666,651 666,651L599,718ZM241,360Q241,360 241,360Q241,360 241,360Q241,360 241,360Q241,360 241,360L241,360Q241,360 241,360Q241,360 241,360L241,360Q241,360 241,360Q241,360 241,360L241,360ZM599,718L599,718Q599,718 599,718Q599,718 599,718L599,718Q599,718 599,718Q599,718 599,718L599,718Q599,718 599,718Q599,718 599,718Q599,718 599,718Q599,718 599,718Z"
                            )
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }
            .build()
    val camera =
        ImageVector.Builder("photo_camera", 24.dp, 24.dp, 960f, 960f)
            .apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M480,700Q555,700 607.5,647.5Q660,595 660,520Q660,445 607.5,392.5Q555,340 480,340Q405,340 352.5,392.5Q300,445 300,520Q300,595 352.5,647.5Q405,700 480,700ZM480,620Q438,620 409,591Q380,562 380,520Q380,478 409,449Q438,420 480,420Q522,420 551,449Q580,478 580,520Q580,562 551,591Q522,620 480,620ZM160,840Q127,840 103.5,816.5Q80,793 80,760L80,280Q80,247 103.5,223.5Q127,200 160,200L286,200L336,146Q347,134 362.5,127Q378,120 395,120L565,120Q582,120 597.5,127Q613,134 624,146L674,200L800,200Q833,200 856.5,223.5Q880,247 880,280L880,760Q880,793 856.5,816.5Q833,840 800,840L160,840ZM160,760L800,760Q800,760 800,760Q800,760 800,760L800,280Q800,280 800,280Q800,280 800,280L638,280L565,200L395,200L322,280L160,280Q160,280 160,280Q160,280 160,280L160,760Q160,760 160,760Q160,760 160,760ZM480,520Q480,520 480,520Q480,520 480,520L480,520Q480,520 480,520Q480,520 480,520L480,520L480,520L480,520L480,520L480,520Q480,520 480,520Q480,520 480,520L480,520Q480,520 480,520Q480,520 480,520L480,520Z"
                            )
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }
            .build()
    val sustained_gaming =
        ImageVector.Builder("timer", 24.dp, 24.dp, 960f, 960f)
            .apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M400,120Q383,120 371.5,108.5Q360,97 360,80Q360,63 371.5,51.5Q383,40 400,40L560,40Q577,40 588.5,51.5Q600,63 600,80Q600,97 588.5,108.5Q577,120 560,120L400,120ZM480,560Q497,560 508.5,548.5Q520,537 520,520L520,360Q520,343 508.5,331.5Q497,320 480,320Q463,320 451.5,331.5Q440,343 440,360L440,520Q440,537 451.5,548.5Q463,560 480,560ZM480,880Q406,880 340.5,851.5Q275,823 226,774Q177,725 148.5,659.5Q120,594 120,520Q120,446 148.5,380.5Q177,315 226,266Q275,217 340.5,188.5Q406,160 480,160Q542,160 599,180Q656,200 706,238L734,210Q745,199 762,199Q779,199 790,210Q801,221 801,238Q801,255 790,266L762,294Q800,344 820,401Q840,458 840,520Q840,594 811.5,659.5Q783,725 734,774Q685,823 619.5,851.5Q554,880 480,880ZM480,800Q596,800 678,718Q760,636 760,520Q760,404 678,322Q596,240 480,240Q364,240 282,322Q200,404 200,520Q200,636 282,718Q364,800 480,800ZM480,520Q480,520 480,520Q480,520 480,520Q480,520 480,520Q480,520 480,520Q480,520 480,520Q480,520 480,520Q480,520 480,520Q480,520 480,520Z"
                            )
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }
            .build()
    val balanced_performance =
        ImageVector.Builder("speed", 24.dp, 24.dp, 960f, 960f)
            .apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M418,620Q442,644 480,643.5Q518,643 536,616L705,363Q714,349 702.5,337.5Q691,326 677,335L424,504Q397,522 395.5,559Q394,596 418,620ZM480,160Q516,160 551,166Q586,172 619,185Q635,191 653,207.5Q671,224 663,239L663,239Q655,254 627,259Q599,264 582,258Q557,249 531.5,244.5Q506,240 480,240Q347,240 253.5,333.5Q160,427 160,560Q160,602 171.5,643Q183,684 204,720L756,720Q779,682 789.5,641Q800,600 800,556Q800,530 795.5,505Q791,480 782,456Q776,439 780,423Q784,407 798,396L798,396Q811,386 826.5,390Q842,394 848,408Q863,443 871,479.5Q879,516 880,554Q881,611 867,663Q853,715 826,762Q815,780 796,790Q777,800 756,800L204,800Q183,800 164,790Q145,780 134,762Q108,717 94,666.5Q80,616 80,560Q80,477 111.5,404.5Q143,332 197.5,277.5Q252,223 325,191.5Q398,160 480,160ZM487,473L487,473Q487,473 487,473Q487,473 487,473Q487,473 487,473Q487,473 487,473Q487,473 487,473Q487,473 487,473L487,473L487,473L487,473Q487,473 487,473Q487,473 487,473Q487,473 487,473Q487,473 487,473Z"
                            )
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }
            .build()
    val minimal_throttling =
        ImageVector.Builder("bolt", 24.dp, 24.dp, 960f, 960f)
            .apply {
                addPath(
                    pathData =
                        PathParser()
                            .parsePathString(
                                "M422,728L629,480L469,480L498,253L313,520L452,520L422,728ZM360,600L236,600Q212,600 200.5,578.5Q189,557 203,537L502,107Q512,93 528,87.5Q544,82 561,88Q578,94 586,109Q594,124 592,141L560,400L715,400Q741,400 751.5,423Q762,446 745,466L416,860Q405,873 389,877Q373,881 358,874Q343,867 334.5,852.5Q326,838 328,821L360,600ZM471,490L471,490L471,490L471,490L471,490L471,490L471,490Z"
                            )
                            .toNodes(),
                    fill = SolidColor(Color.Black),
                )
            }
            .build()
}

@Composable
fun ThermalProfileIcon(resource: Int, compact: Boolean = false, selected: Boolean = false) {
    val symbol =
        when (resource) {
            R.drawable.ic_thermal_default -> ProfileSymbols.default
            R.drawable.ic_thermal_conservative -> ProfileSymbols.conservative
            R.drawable.ic_thermal_dialer -> ProfileSymbols.dialer
            R.drawable.ic_thermal_camera -> ProfileSymbols.camera
            R.drawable.ic_thermal_sustained_gaming -> ProfileSymbols.sustained_gaming
            R.drawable.ic_thermal_balanced_performance -> ProfileSymbols.balanced_performance
            R.drawable.ic_thermal_minimal_throttling -> ProfileSymbols.minimal_throttling
            else -> ProfileSymbols.default
        }
    if (compact) {
        org.lineageos.settings.compose.ChoiceIcon(symbol, selected)
        return
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(symbol, null, Modifier.size(24.dp))
        }
    }
}
