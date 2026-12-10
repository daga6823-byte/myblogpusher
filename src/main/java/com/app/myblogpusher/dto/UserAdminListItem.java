package com.app.myblogpusher.dto;

import lombok.Getter;

@Getter
public class UserAdminListItem {

	private final Long userId;
	private final String loginId;
	private final String userName;
	private final Integer role;
	private final String userStatus;

	public UserAdminListItem(
			Long userId,
			String loginId,
			String userName,
			Integer role,
			String userStatus) {
		this.userId = userId;
		this.loginId = loginId;
		this.userName = userName;
		this.role = role;
		this.userStatus = userStatus;
	}
}