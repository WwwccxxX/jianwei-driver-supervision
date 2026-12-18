import torch
import torch.nn as nn
from app.adapters.emotion.EfficientFace import efficient_face


class CBAM(nn.Module):
    def __init__(self, channels: int, reduction: int = 16):
        super().__init__()
        hidden = max(channels // reduction, 8)
        self.avg_pool = nn.AdaptiveAvgPool2d(1)
        self.max_pool = nn.AdaptiveMaxPool2d(1)
        self.channel_mlp = nn.Sequential(
            nn.Conv2d(channels, hidden, kernel_size=1, bias=False),
            nn.ReLU(inplace=True),
            nn.Conv2d(hidden, channels, kernel_size=1, bias=False),
        )
        self.channel_gate = nn.Sigmoid()
        self.spatial_conv = nn.Conv2d(2, 1, kernel_size=7, padding=3, bias=False)
        self.spatial_gate = nn.Sigmoid()

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        avg_att = self.channel_mlp(self.avg_pool(x))
        max_att = self.channel_mlp(self.max_pool(x))
        x = x * self.channel_gate(avg_att + max_att)
        avg_map = torch.mean(x, dim=1, keepdim=True)
        max_map, _ = torch.max(x, dim=1, keepdim=True)
        spatial = torch.cat([avg_map, max_map], dim=1)
        x = x * self.spatial_gate(self.spatial_conv(spatial))
        return x


class EfficientFaceViTCBAM(nn.Module):
    def __init__(self, num_classes: int = 7, d_model: int = 256, nhead: int = 8, num_layers: int = 2, dropout: float = 0.1, pretrained_path: str = None):
        super().__init__()
        backbone = efficient_face()
        if pretrained_path:
            _load_pretrained_efficientface(backbone, pretrained_path)
        self.backbone_features = nn.Sequential(backbone.conv1, backbone.maxpool, nn.Sequential(_EfficientFaceFeatureStem(backbone)))
        self.cbam = CBAM(channels=1024)
        self.token_proj = nn.Conv2d(1024, d_model, kernel_size=1, bias=False)
        self.norm = nn.LayerNorm(d_model)
        encoder_layer = nn.TransformerEncoderLayer(d_model=d_model, nhead=nhead, dim_feedforward=d_model * 4, dropout=dropout, batch_first=True, activation='gelu', norm_first=True)
        self.transformer = nn.TransformerEncoder(encoder_layer, num_layers=num_layers)
        self.cls_head = nn.Sequential(nn.Linear(d_model, d_model // 2), nn.GELU(), nn.Dropout(dropout), nn.Linear(d_model // 2, num_classes))

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        feat = self.backbone_features(x)
        feat = self.cbam(feat)
        tokens = self.token_proj(feat)
        bsz, dim, h, w = tokens.shape
        tokens = tokens.view(bsz, dim, h * w).transpose(1, 2)
        tokens = self.norm(tokens)
        tokens = self.transformer(tokens)
        pooled = tokens.mean(dim=1)
        return self.cls_head(pooled)


class _EfficientFaceFeatureStem(nn.Module):
    def __init__(self, backbone: nn.Module):
        super().__init__()
        self.stage2 = backbone.stage2
        self.stage3 = backbone.stage3
        self.stage4 = backbone.stage4
        self.modulator = backbone.modulator
        self.local = backbone.local
        self.conv5 = backbone.conv5

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        x = self.modulator(self.stage2(x)) + self.local(x)
        x = self.stage3(x)
        x = self.stage4(x)
        x = self.conv5(x)
        return x


def _load_pretrained_efficientface(backbone: nn.Module, pretrained_path: str) -> None:
    checkpoint = torch.load(pretrained_path, map_location='cpu', weights_only=True)
    state_dict = checkpoint['state_dict'] if isinstance(checkpoint, dict) and 'state_dict' in checkpoint else checkpoint
    cleaned_state = {k.replace('module.', ''): v for k, v in state_dict.items()}
    backbone.load_state_dict(cleaned_state, strict=False)


def efficientface_vit_cbam(num_classes: int = 7, **kwargs) -> EfficientFaceViTCBAM:
    return EfficientFaceViTCBAM(num_classes=num_classes, **kwargs)
