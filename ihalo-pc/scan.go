package main

import (
	"fmt"
	"net"
	"sort"
	"sync"
	"time"
)

// scan looks for devices with ADB over Wi-Fi on (port 5555) on every local /24 network.
func scan() []string {
	var bases []net.IP
	ifaces, _ := net.Interfaces()
	for _, ifc := range ifaces {
		if ifc.Flags&net.FlagUp == 0 || ifc.Flags&net.FlagLoopback != 0 {
			continue
		}
		addrs, _ := ifc.Addrs()
		for _, a := range addrs {
			ipn, ok := a.(*net.IPNet)
			if !ok {
				continue
			}
			ip := ipn.IP.To4()
			if ip == nil || !ip.IsPrivate() {
				continue
			}
			bases = append(bases, net.IPv4(ip[0], ip[1], ip[2], 0).To4())
		}
	}
	var mu sync.Mutex
	var found []string
	sem := make(chan struct{}, 96)
	var wg sync.WaitGroup
	seen := map[string]bool{}
	for _, b := range bases {
		key := b.String()
		if seen[key] {
			continue
		}
		seen[key] = true
		for i := 1; i < 255; i++ {
			addr := fmt.Sprintf("%d.%d.%d.%d:5555", b[0], b[1], b[2], i)
			wg.Add(1)
			sem <- struct{}{}
			go func() {
				defer wg.Done()
				defer func() { <-sem }()
				c, err := net.DialTimeout("tcp", addr, 400*time.Millisecond)
				if err == nil {
					c.Close()
					mu.Lock()
					found = append(found, addr[:len(addr)-5])
					mu.Unlock()
				}
			}()
		}
	}
	wg.Wait()
	sort.Strings(found)
	return found
}
