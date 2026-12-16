"""Selenium WebDriver Browser E2E Automation Suite for RouteMate Website."""
import os
import pytest
from selenium import webdriver
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.common.by import By


@pytest.fixture(scope="module")
def browser():
    opts = Options()
    opts.add_argument("--headless=new")
    opts.add_argument("--no-sandbox")
    opts.add_argument("--disable-dev-shm-usage")
    opts.set_capability("goog:loggingPrefs", {"browser": "ALL"})
    try:
        drv = webdriver.Chrome(options=opts)
    except Exception as exc:
        pytest.skip(f"ChromeDriver unavailable: {exc}")
    drv.set_window_size(1440, 900)
    yield drv
    drv.quit()


def test_selenium_login_page_and_no_severe_errors(browser):
    base_url = os.getenv("WEB_BASE_URL", "http://localhost:5175")
    browser.get(f"{base_url}/login")
    assert "RouteMate" in browser.title or len(browser.find_elements(By.TAG_NAME, "img")) > 0
    logs = [l for l in browser.get_log("browser") if l.get("level") == "SEVERE"]
    assert len(logs) == 0, f"SEVERE browser console errors: {logs}"


def test_selenium_responsive_mobile_viewport(browser):
    base_url = os.getenv("WEB_BASE_URL", "http://localhost:5175")
    browser.set_window_size(390, 844)
    browser.get(f"{base_url}/login")
    overflow = browser.execute_script("return document.documentElement.scrollWidth > window.innerWidth;")
    assert not overflow, "Horizontal overflow detected at 390x844 mobile viewport"
