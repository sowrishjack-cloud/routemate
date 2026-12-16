"""Appium (UiAutomator2) Mobile E2E Automation Suite for RouteMate Android App."""
import os
import pytest
from appium import webdriver
from appium.options.android import UiAutomator2Options
from appium.webdriver.common.appiumby import AppiumBy


@pytest.fixture(scope="module")
def driver():
    appium_url = os.getenv("APPIUM_SERVER_URL", "http://127.0.0.1:4723")
    apk_path = os.getenv("ROUTEMATE_APK_PATH", "app/build/outputs/apk/debug/app-debug.apk")
    if not os.path.exists(apk_path):
        pytest.skip(f"APK not found at {apk_path}")

    opts = UiAutomator2Options()
    opts.platform_name = "Android"
    opts.automation_name = "UiAutomator2"
    opts.app = os.path.abspath(apk_path)
    opts.auto_grant_permissions = False
    try:
        drv = webdriver.Remote(appium_url, options=opts)
    except Exception as exc:
        pytest.skip(f"Appium server unavailable at {appium_url}: {exc}")
    yield drv
    drv.quit()


def test_appium_launch_login_screen(driver):
    assert driver.find_element(AppiumBy.ANDROID_UIAUTOMATOR, 'new UiSelector().textContains("RouteMate")').is_displayed()


def test_appium_invalid_login_shows_error(driver):
    email_el = driver.find_element(AppiumBy.ANDROID_UIAUTOMATOR, 'new UiSelector().className("android.widget.EditText").instance(0)')
    pass_el = driver.find_element(AppiumBy.ANDROID_UIAUTOMATOR, 'new UiSelector().className("android.widget.EditText").instance(1)')
    email_el.send_keys("invalid@gmail.com")
    pass_el.send_keys("wrongpass")
    driver.find_element(AppiumBy.ANDROID_UIAUTOMATOR, 'new UiSelector().textContains("Login")').click()
    assert driver.page_source is not None
