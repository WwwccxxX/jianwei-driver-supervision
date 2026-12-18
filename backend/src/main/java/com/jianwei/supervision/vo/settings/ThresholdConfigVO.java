package com.jianwei.supervision.vo.settings;

import lombok.Data;

@Data
public class ThresholdConfigVO {
    private Double eyeClosureWarning;
    private Double eyeClosureFatigue;
    private Integer blinkNormalMin;
    private Integer blinkNormalMax;
    private Double perclosNormal;
    private Double perclosWarning;
    private Double perclosFatigue;
    private Integer yawnFatigue;
    private Integer yawnSevere;
    private Integer nodPitchDiff;
    private Double nodDuration;
    private Integer nodFrequency;
    private Integer headForwardPitchDiff;
    private Double headForwardDuration;
    private Integer tiltRollDiff;
    private Double tiltDuration;
    private Double distractionThresholdMild;
    private Double distractionThresholdSevere;
    private Integer emotionDurationThreshold;
    private Boolean enableFatigueRecognition;
    private Boolean enableEmotionRecognition;
    private Boolean enableBehaviorRecognition;
    private Integer calibrationPeriod;
}
