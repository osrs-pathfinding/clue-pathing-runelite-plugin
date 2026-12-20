package com.shortestclue.debug;

import static org.junit.Assert.assertNotNull;

import org.junit.Test;

public class PanelIconTest
{
	@Test
	public void panelIconIsOnTheClasspath()
	{
		// Without it the debug panel is never added to the sidebar
		assertNotNull(ShortestClueDebugPlugin.class.getResource(ShortestClueDebugPlugin.PANEL_ICON));
	}
}
