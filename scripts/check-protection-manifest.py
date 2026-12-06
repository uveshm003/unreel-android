"""Verify the protection entry points in the decoded final APK manifest."""
import sys
from xml.etree import ElementTree

root = ElementTree.parse(sys.stdin).getroot()
android = "{http://schemas.android.com/apk/res/android}"
pkg = root.attrib["package"]


def component(kind, simple_name, exported):
    name = pkg + "." + simple_name
    for node in root.findall("application/" + kind):
        if node.get(android + "name") in (name, "." + simple_name):
            if node.get(android + "exported") == exported:
                return node
    sys.exit(f"Missing {name} with exported={exported}")


def require(node, path, attribute, value):
    if not any(child.get(android + attribute) == value for child in node.findall(path)):
        sys.exit(f"Missing {path} with {attribute}={value}")


service = component("service", "service.accessibility.UnreelAccessibilityService", "true")
if service.get(android + "permission") != "android.permission.BIND_ACCESSIBILITY_SERVICE":
    sys.exit("Accessibility service must require the system bind permission")
require(service, "meta-data", "name", "android.accessibilityservice")
require(service, "intent-filter/action", "name", "android.accessibilityservice.AccessibilityService")
pause = component("activity", "PauseActivity", "false")
require(pause, "intent-filter/action", "name", "io.github.uveshm003.unreel.PAUSE_SHORTS")
share = component("activity", "SharedShortActivity", "true")
require(share, "intent-filter/action", "name", "android.intent.action.SEND")
require(share, "intent-filter/data", "mimeType", "text/plain")
widget = component("receiver", "widget.ShortsWidgetReceiver", "false")
require(widget, "meta-data", "name", "android.appwidget.provider")
