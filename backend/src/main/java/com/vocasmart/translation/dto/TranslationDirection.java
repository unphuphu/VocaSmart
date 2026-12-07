package com.vocasmart.translation.dto;

import com.vocasmart.ai.gateway.Direction;

/** Chiều dịch trên API (kiến trúc 5.5): {@code EN_VI} hoặc {@code VI_EN}. */
public enum TranslationDirection {

	EN_VI(Direction.EN_TO_VI), VI_EN(Direction.VI_TO_EN);

	private final Direction gatewayDirection;

	TranslationDirection(Direction gatewayDirection) {
		this.gatewayDirection = gatewayDirection;
	}

	public Direction toGateway() {
		return gatewayDirection;
	}

}
