package dev.vtoppp.vtop.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.ui.theme.AppDimens

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun OrganicQuestionCard(
        modifier: Modifier = Modifier,
) {
    var questionIndex by remember { mutableIntStateOf(SessionGreeting.questionIndex) }
    var shapeIndex by remember { mutableIntStateOf(SessionGreeting.shapeIndex) }
    var previousShapeIndex by remember { mutableIntStateOf(shapeIndex) }
    val currentQuestion = IntriguingQuestions[questionIndex.coerceIn(IntriguingQuestions.indices)]
    val morphProgress = remember { androidx.compose.animation.core.Animatable(1f) }
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(shapeIndex) {
        if (shapeIndex == previousShapeIndex) return@LaunchedEffect
        morphProgress.snapTo(0f)
        morphProgress.animateTo(1f, spatialSpec)
        previousShapeIndex = shapeIndex
    }
    val morph =
            remember(previousShapeIndex, shapeIndex) {
                androidx.graphics.shapes.Morph(
                        QuestionCardShapes[previousShapeIndex.coerceIn(QuestionCardShapes.indices)],
                        QuestionCardShapes[shapeIndex.coerceIn(QuestionCardShapes.indices)],
                )
            }
    val rawPath = remember { androidx.compose.ui.graphics.Path() }
    val shapeColor = MaterialTheme.colorScheme.secondaryContainer
    val interactionSource = remember {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by
            animateFloatAsState(
                    targetValue = if (isPressed) 0.94f else 1f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "questionPress",
            )

    Box(
            modifier = modifier,
            contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
                modifier =
                        Modifier.wrapContentSize(align = Alignment.CenterEnd, unbounded = true)
                                .requiredSize(118.dp)
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                }
                                .drawBehind {
                                    rawPath.rewind()
                                    morph.toPath(morphProgress.value, rawPath)
                                    val matrix = androidx.compose.ui.graphics.Matrix()
                                    matrix.scale(size.width, size.height)
                                    rawPath.transform(matrix)
                                    val bounds = rawPath.getBounds()
                                    rawPath.translate(
                                            androidx.compose.ui.geometry.Offset(
                                                    size.width / 2f - bounds.center.x,
                                                    size.height / 2f - bounds.center.y,
                                            ),
                                    )
                                    drawPath(rawPath, shapeColor)
                                }
                                .clickable(
                                        interactionSource = interactionSource,
                                        indication = null
                                ) {
                                    // user presses it if it feels intriguing
                                    questionIndex = (questionIndex + 1) % IntriguingQuestions.size
                                    shapeIndex = (shapeIndex + 1) % QuestionCardShapes.size
                                },
                contentAlignment = Alignment.Center,
        ) {
            val questionSlideSpatial = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
            val questionFadeEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            Box(
                    modifier = Modifier.fillMaxSize().padding(AppDimens.CompactPadding),
                    contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                        targetState = currentQuestion,
                        transitionSpec = {
                            (slideInVertically(questionSlideSpatial) { it / 3 } +
                                    fadeIn(questionFadeEffects)) togetherWith
                                    (slideOutVertically(questionSlideSpatial) { -it / 3 } +
                                            fadeOut(questionFadeEffects))
                        },
                        label = "questionText",
                ) { question ->
                    Text(
                            text = question,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
