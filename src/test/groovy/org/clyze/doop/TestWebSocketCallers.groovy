package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 145 (--open-programs jackee): WebSocket callbacks get what their callers in the program
 * give them. ChatEndpoint's @OnMessage parameter gets what its decoder (MsgDecoder.decode)
 * returns; its encoder (MsgEncoder.encode) gets the Reply that open() sends with sendObject; the
 * EchoHandler that EchoEndpoint registers with addMessageHandler runs on that very object, while
 * UnusedHandler, never registered, never runs. The text message itself comes from the network: a
 * mock String.
 */
class TestWebSocketCallers extends DoopSpec {

    def "Test 145 (WebSocket callbacks and their callers)"() {
        when:
        String dir = 'tests/145-websocket-callers'
        Analysis analysis = analyzeTest('145-websocket-callers', "${dir}/145-websocket-callers.jar",
                    ['-l', "${dir}/145-websocket-callers-lib.jar", '--open-programs', 'jackee',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-145-websocket-callers')
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set
        Map<String, Set<String>> pointsTo = [:].withDefault { [] as Set }
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3].startsWith('<app.')) pointsTo[t[3]] << t[1]
        }

        then:
        pointsTo['<app.ChatEndpoint: void onMessage(app.Msg,jakarta.websocket.Session)>/m#_0'] ==
            ['<app.MsgDecoder: app.Msg decode(java.lang.String)>/new app.Msg/0'] as Set
        pointsTo['<app.MsgEncoder: java.lang.String encode(app.Reply)>/r#_0'] ==
            ['<app.ChatEndpoint: void open(jakarta.websocket.Session)>/new app.Reply/0'] as Set
        pointsTo['<app.EchoHandler: void onMessage(java.lang.String)>/this#_0'] ==
            ['<app.EchoEndpoint: void onOpen(jakarta.websocket.Session,jakarta.websocket.EndpointConfig)>/new app.EchoHandler/0'] as Set
        pointsTo['<app.EchoHandler: void onMessage(java.lang.String)>/text#_0'] == ['java.lang.String::MockObject'] as Set
        reachable.contains('<app.EchoEndpoint: void seen(java.lang.String)>')
        !reachable.contains('<app.UnusedHandler: void onMessage(java.lang.String)>')
    }
}
